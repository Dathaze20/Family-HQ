package io.github.dathaze20.familyhq

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * "Mason finished Make your bed. Tap to approve." Pings a parent's phone when a kid's job is
 * waiting, without any server (the free Firebase plan has none to send pushes):
 *  - while the app is alive in the background, the live approvals list triggers it at once;
 *  - when the app is closed, Android checks every 15 minutes or so and pings for anything new.
 * Each waiting job pings once, on each parent phone. Nothing pings while the app is on screen,
 * since the gold "to approve" button already shows it there.
 */
object JobAlerts {
    private const val CHANNEL = "approvals"
    private const val PREFS = "family_hq_alerts"
    private const val NOTE_ID = 4201

    /** True while Family HQ is on screen (set by the activity). */
    @Volatile var appVisible = false

    data class Waiting(val id: String, val kid: String, val title: String, val emoji: String)

    /** Starts the every-15-minutes check. Safe to call on every launch: it never doubles up. */
    fun schedule(context: Context) {
        val req = PeriodicWorkRequestBuilder<PendingCheckWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("pending-check", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /**
     * Pings for jobs this phone hasn't pinged about yet. The very first time, everything already
     * waiting is just remembered, so installing the app doesn't set off a pile of old alerts.
     */
    @Synchronized
    fun onWaiting(context: Context, waiting: List<Waiting>) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ids = waiting.map { it.id }.toSet()
        val first = !p.getBoolean("started", false)
        val seen = p.getStringSet("seen", emptySet()) ?: emptySet()
        val fresh = waiting.filter { it.id !in seen }
        // Keep only what is still waiting, so the list stays small.
        p.edit().putBoolean("started", true).putStringSet("seen", (seen intersect ids) + fresh.map { it.id }).apply()
        if (first || fresh.isEmpty() || appVisible) return
        notify(context, fresh, waiting.size)
    }

    /** Pings for walkie messages from other phones that this phone hasn't heard yet (app not on screen). */
    @Synchronized
    fun onRadio(context: Context, incoming: List<io.github.dathaze20.familyhq.data.RadioMessage>) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = p.getLong("radioAt", -1L)
        val newest = incoming.maxOfOrNull { it.at } ?: return
        if (last < 0) { p.edit().putLong("radioAt", newest).apply(); return }
        val fresh = incoming.filter { it.at > last }
        if (fresh.isEmpty()) return
        p.edit().putLong("radioAt", newest).apply()
        if (appVisible || !canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("radio", "Walkie-talkie", NotificationManager.IMPORTANCE_HIGH))
        val who = fresh.map { it.name }.distinct().joinToString(" & ")
        val note = NotificationCompat.Builder(context, "radio")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("🎙 $who sent a walkie message")
            .setContentText("Tap to listen")
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(4202, note) }
    }

    private fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notify(context: Context, fresh: List<Waiting>, total: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Jobs to approve", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When a kid finishes a job that pays, so you can approve it."
            },
        )
        val one = fresh.first()
        val title = if (fresh.size == 1) "${one.kid} finished ${one.title} ${one.emoji}".trim() else "${fresh.size} jobs finished"
        val text = if (fresh.size == 1) {
            if (total > 1) "Tap to approve · $total waiting" else "Tap to approve"
        } else {
            fresh.joinToString(" · ") { "${it.kid}: ${it.title}" }
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setNumber(total)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTE_ID, note) }
    }
}

/** The closed-app check: asks Firebase what's waiting and pings for anything new. */
class PendingCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (FirebaseApp.getApps(applicationContext).isEmpty()) return Result.success()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return runCatching {
            val db = FirebaseFirestore.getInstance()
            val fid = db.collection("users").document(uid).get().await().getString("familyId") ?: return Result.success()
            val fam = db.collection("families").document(fid)
            val names = fam.collection("members").get().await().documents.associate { it.id to (it.getString("name") ?: "") }
            val waiting = fam.collection("completions").whereEqualTo("status", "pending").get().await().documents.map {
                JobAlerts.Waiting(it.id, names[it.getString("kidId")] ?: "A kid", it.getString("title") ?: "a job", it.getString("emoji") ?: "")
            }
            JobAlerts.onWaiting(applicationContext, waiting)
            val device = applicationContext.getSharedPreferences("family_hq_device", Context.MODE_PRIVATE).getString("id", "") ?: ""
            val radio = fam.collection("cheers").whereEqualTo("kind", "radio").get().await().documents.map {
                io.github.dathaze20.familyhq.data.RadioMessage(it.id, it.getString("from") ?: "", it.getString("name") ?: "", "", it.getLong("sent") ?: 0L, it.getString("device") ?: "")
            }.filter { it.device != device }
            JobAlerts.onRadio(applicationContext, radio)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
