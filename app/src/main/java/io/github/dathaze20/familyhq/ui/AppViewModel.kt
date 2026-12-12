package io.github.dathaze20.familyhq.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import io.github.dathaze20.familyhq.FamilyHqApp
import io.github.dathaze20.familyhq.auth.GoogleSignIn
import io.github.dathaze20.familyhq.data.Completion
import io.github.dathaze20.familyhq.data.Family
import io.github.dathaze20.familyhq.data.FamilyRepository
import io.github.dathaze20.familyhq.data.LedgerEntry
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Reward
import io.github.dathaze20.familyhq.data.Role
import io.github.dathaze20.familyhq.data.Task
import io.github.dathaze20.familyhq.update.AppUpdater
import io.github.dathaze20.familyhq.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Where the app is. Kept as plain state rather than a nav library: there are only a few rooms. */
sealed interface Screen {
    data object Picker : Screen
    data class KidHome(val kidId: String) : Screen
    data class Mission(val kidId: String) : Screen
    data class Goals(val kidId: String) : Screen
    data class Parent(val memberId: String) : Screen
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {

    val firebaseReady = FamilyHqApp.firebaseReady

    private val repo: FamilyRepository? = if (firebaseReady) FamilyRepository(FirebaseFirestore.getInstance()) else null
    private val auth: FirebaseAuth? = if (firebaseReady) FirebaseAuth.getInstance() else null

    private val _uid = MutableStateFlow(auth?.currentUser?.uid)
    val uid: StateFlow<String?> = _uid.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { _uid.value = it.currentUser?.uid }

    init {
        auth?.addAuthStateListener(authListener)
    }

    private val _today = MutableStateFlow(LocalDate.now().toString())
    val today: StateFlow<String> = _today.asStateFlow()

    /** Called on every resume so a phone left on overnight rolls over to the new day. */
    fun refreshDay() {
        _today.value = LocalDate.now().toString()
    }

    /** null = still loading, "" = signed in but in no family yet. */
    val familyId: StateFlow<String?> = _uid.flatMapLatest { u ->
        if (u == null || repo == null) flowOf(null) else repo.userFamilyId(u).map { it ?: "" }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun <T> perFamily(empty: T, source: (FamilyRepository, String) -> Flow<T>): StateFlow<T> =
        familyId.flatMapLatest { fid ->
            if (fid.isNullOrEmpty() || repo == null) flowOf(empty) else source(repo, fid)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, empty)

    val family: StateFlow<Family?> = perFamily(null) { r, f -> r.familyFlow(f) }
    val members: StateFlow<List<Member>> = perFamily(emptyList()) { r, f -> r.members(f) }
    val tasks: StateFlow<List<Task>> = perFamily(emptyList()) { r, f -> r.tasks(f) }
    val pending: StateFlow<List<Completion>> = perFamily(emptyList()) { r, f -> r.pending(f) }
    val ledger: StateFlow<List<LedgerEntry>> = perFamily(emptyList()) { r, f -> r.ledger(f) }
    val rewards: StateFlow<List<Reward>> = perFamily(emptyList()) { r, f -> r.rewards(f) }

    val todayCompletions: StateFlow<List<Completion>> =
        combine(familyId, _today) { fid, day -> fid to day }
            .flatMapLatest { (fid, day) ->
                if (fid.isNullOrEmpty() || repo == null) flowOf(emptyList()) else repo.completions(fid, day)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _screen = MutableStateFlow<Screen>(Screen.Picker)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun go(s: Screen) {
        _screen.value = s
    }

    // ---------- account ----------

    fun signIn(activity: Activity) = work {
        when (val r = GoogleSignIn.signIn(activity)) {
            GoogleSignIn.Result.Success, GoogleSignIn.Result.Cancelled -> Unit
            is GoogleSignIn.Result.Failed -> _message.value = r.message
        }
    }

    fun signOut(activity: Activity) = work {
        GoogleSignIn.signOut(activity)
        _screen.value = Screen.Picker
    }

    private fun myName(): String = auth?.currentUser?.displayName?.substringBefore(' ')?.ifBlank { null } ?: "Parent"

    fun createFamily(name: String) = work {
        val u = _uid.value ?: return@work
        repo?.createFamily(u, myName(), name.trim().ifBlank { "Our Family" })
    }

    fun joinFamily(code: String) = work {
        val u = _uid.value ?: return@work
        val ok = repo?.joinFamily(u, myName(), code) ?: false
        if (!ok) _message.value = "No family has that code. Check it and try again."
    }

    // ---------- profiles ----------

    fun addKid(name: String, colorIndex: Int, avatar: String?) = familyWork { r, f ->
        r.addMember(f, name.trim(), Role.KID, colorIndex, avatar, members.value.size)
    }

    fun updateMember(id: String, name: String, colorIndex: Int, avatar: String?) = familyWork { r, f ->
        r.updateMember(f, id, name.trim(), colorIndex, avatar)
    }

    fun deleteMember(id: String) = familyWork { r, f -> r.deleteMember(f, id) }

    fun setPin(memberId: String, pin: String) = familyWork { r, f ->
        r.setPin(f, memberId, pin)
        _message.value = "PIN saved."
    }

    // ---------- routine ----------

    fun addTask(emoji: String, title: String, detail: String, cents: Long) = familyWork { r, f ->
        r.addTask(f, emoji.ifBlank { "⭐" }, title.trim(), detail.trim(), cents, (tasks.value.maxOfOrNull { it.order } ?: -1) + 1)
    }

    fun deleteTask(id: String) = familyWork { r, f -> r.deleteTask(f, id) }

    fun markDone(kidId: String, task: Task) = familyWork { r, f -> r.markDone(f, kidId, task, _today.value) }

    // ---------- rewards ----------

    fun addReward(emoji: String, title: String, cents: Long, photo: String?) = familyWork { r, f ->
        r.addReward(f, emoji.ifBlank { "🎁" }, title.trim(), cents, photo, (rewards.value.maxOfOrNull { it.order } ?: -1) + 1)
    }

    fun addStarterRewards() = familyWork { r, f ->
        r.addStarterRewards(f, (rewards.value.maxOfOrNull { it.order } ?: -1) + 1)
    }

    fun deleteReward(id: String) = familyWork { r, f -> r.deleteReward(f, id) }

    fun setGoal(kidId: String, rewardId: String?) = familyWork { r, f -> r.setGoal(f, kidId, rewardId) }

    // ---------- money ----------

    fun approve(items: List<Completion>) = familyWork { r, f -> r.approve(f, items, _uid.value ?: "") }

    fun reject(c: Completion) = familyWork { r, f -> r.reject(f, c) }

    fun addLedgerEntry(kidId: String, cents: Long, reason: String) = familyWork { r, f ->
        r.addLedgerEntry(f, kidId, cents, reason.trim(), _uid.value ?: "")
    }

    // ---------- updates ----------

    private val updater = AppUpdater(app)

    /** Version shown in the Family section. */
    val versionName: String = updater.installedVersionName

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update.asStateFlow()

    private var lastCheck = 0L

    /**
     * Asks GitHub for a newer release, quietly. Called on every resume but only really runs every
     * few hours, so the banner appears by itself without anyone pressing anything.
     */
    fun checkForUpdate(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCheck < UPDATE_INTERVAL_MS) return
        when (_update.value) {
            is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Available -> if (!force) return
            else -> Unit
        }
        lastCheck = now
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { updater.check(AppUpdater.GITHUB_REPO) }
            // A quiet check never shows failures; a parent pressing the button does.
            _update.value = if (result is UpdateState.Failed && !force) UpdateState.Idle else result
        }
    }

    private var found: io.github.dathaze20.familyhq.update.AvailableUpdate? = null

    fun installUpdate() {
        val available = (_update.value as? UpdateState.Available)?.update ?: found ?: return
        found = available
        if (!updater.canInstallPackages()) {
            _update.value = UpdateState.NeedsInstallPermission
            updater.openInstallPermissionSettings()
            return
        }
        _update.value = UpdateState.Downloading(0)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                updater.downloadAndInstall(available) { p -> _update.value = UpdateState.Downloading(p) }
            }
            _update.value = if (result is UpdateState.ReadyToInstall) UpdateState.Available(available) else result
        }
    }

    /** After the install-permission screen, carry on with the update already found. */
    fun retryUpdate() {
        val f = found
        if (f != null) {
            _update.value = UpdateState.Available(f)
            installUpdate()
        } else {
            checkForUpdate(force = true)
        }
    }

    fun dismissUpdate() {
        _update.value = UpdateState.Idle
    }

    // ---------- plumbing ----------

    private fun work(block: suspend () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
            } catch (e: Exception) {
                _message.value = e.message ?: "Something went wrong."
            } finally {
                _busy.value = false
            }
        }
    }

    private fun familyWork(block: suspend (FamilyRepository, String) -> Unit) {
        val r = repo ?: return
        val f = familyId.value?.takeIf { it.isNotEmpty() } ?: return
        viewModelScope.launch {
            try {
                block(r, f)
            } catch (e: Exception) {
                _message.value = e.message ?: "Could not save. Check the connection."
            }
        }
    }

    private companion object {
        const val UPDATE_INTERVAL_MS = 3 * 60 * 60 * 1000L
    }

    override fun onCleared() {
        auth?.removeAuthStateListener(authListener)
    }
}
