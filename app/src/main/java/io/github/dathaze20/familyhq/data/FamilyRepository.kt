package io.github.dathaze20.familyhq.data

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * The only place that talks to Firestore.
 *
 * Layout (every family is self-contained, so the same app can serve any family later):
 *
 *   users/{uid}                      { familyId }
 *   joinCodes/{CODE}                 { familyId }
 *   families/{fid}                   { name, joinCode, parentUids[] }
 *   families/{fid}/joins/{uid}       { code }        proof a parent knew the code
 *   families/{fid}/members/{id}      profile circle
 *   families/{fid}/tasks/{id}        routine step
 *   families/{fid}/rewards/{id}      something real to save for
 *   families/{fid}/completions/{id}  a checked-off step, pending until a parent approves
 *   families/{fid}/ledger/{id}       append-only money record; a balance is its sum
 *
 * See firestore.rules for who may read and write each one.
 */
class FamilyRepository(
    private val db: FirebaseFirestore,
    /** Told about any live listener that fails, so the screen can say so instead of going stale. */
    private val onListenError: (Exception) -> Unit = {},
) {

    private fun family(fid: String) = db.collection("families").document(fid)

    // ---------- live reads ----------

    fun userFamilyId(uid: String): Flow<String?> = docFlow(db.collection("users").document(uid)) {
        it?.getString("familyId")
    }

    fun familyFlow(fid: String): Flow<Family?> = docFlow(family(fid)) { d ->
        if (d == null || !d.exists()) null else Family(
            id = d.id,
            name = d.getString("name") ?: "",
            joinCode = d.getString("joinCode") ?: "",
            parentUids = (d.get("parentUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            place = d.getString("place"),
            latitude = d.getDouble("latitude"),
            longitude = d.getDouble("longitude"),
            goal = (d.get("goal") as? Map<*, *>)?.let { g ->
                val title = g["title"] as? String ?: return@let null
                TeamGoal(
                    title = title,
                    emoji = g["emoji"] as? String ?: "🎯",
                    target = (g["target"] as? Number)?.toInt() ?: 0,
                    start = g["start"] as? String ?: "",
                )
            },
        )
    }

    /** Check-offs since a day, for the family goal. One range filter, so no extra index needed. */
    fun completionsSince(fid: String, date: String): Flow<List<Completion>> =
        queryFlow(family(fid).collection("completions").whereGreaterThanOrEqualTo("date", date), ::toCompletion)

    fun teamwork(fid: String, since: String): Flow<List<TeamworkEntry>> =
        queryFlow(family(fid).collection("teamwork").whereGreaterThanOrEqualTo("date", since)) { d ->
            TeamworkEntry(d.id, d.getString("by") ?: "", d.getString("title") ?: "", d.getString("emoji") ?: "⭐", d.getString("date") ?: "")
        }

    // Walkie-talkie messages share the high-fives collection (marked kind "radio" and born "seen",
    // so they never show up as high-fives). That way they work with the rules already published.
    fun radio(fid: String): Flow<List<RadioMessage>> =
        queryFlow(family(fid).collection("cheers").whereEqualTo("kind", "radio")) { d ->
            RadioMessage(d.id, d.getString("from") ?: "", d.getString("name") ?: "", d.getString("clip") ?: "", d.getLong("sent") ?: 0L, d.getString("device") ?: "")
        }

    suspend fun sendRadio(fid: String, from: String, name: String, clip: String, device: String) {
        family(fid).collection("cheers").document().set(
            mapOf(
                "kind" to "radio", "seen" to true, "from" to from, "to" to "", "emoji" to "🎙",
                "name" to name, "clip" to clip, "device" to device, "sent" to System.currentTimeMillis(), "at" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    /** Walkie messages clear themselves after a day so the family's storage never fills up. */
    suspend fun deleteRadio(fid: String, ids: List<String>) {
        if (ids.isEmpty()) return
        val batch = db.batch()
        ids.forEach { batch.delete(family(fid).collection("cheers").document(it)) }
        batch.commit().await()
    }

    fun cheers(fid: String): Flow<List<Cheer>> =
        queryFlow(family(fid).collection("cheers").whereEqualTo("seen", false)) { d ->
            Cheer(d.id, d.getString("from") ?: "", d.getString("to") ?: "", d.getString("emoji") ?: "🙌", false)
        }

    fun members(fid: String): Flow<List<Member>> = queryFlow(family(fid).collection("members")) { d ->
        Member(
            id = d.id,
            name = d.getString("name") ?: "",
            role = if (d.getString("role") == "parent") Role.PARENT else Role.KID,
            colorIndex = (d.getLong("colorIndex") ?: 0L).toInt(),
            avatar = d.getString("avatar"),
            pinHash = d.getString("pinHash"),
            order = (d.getLong("order") ?: 0L).toInt(),
            goalRewardId = d.getString("goalRewardId"),
            archived = d.getBoolean("archived") ?: false,
            title = d.getString("title") ?: "",
        )
    }

    fun rewards(fid: String): Flow<List<Reward>> = queryFlow(family(fid).collection("rewards")) { d ->
        Reward(
            id = d.id,
            title = d.getString("title") ?: "",
            emoji = d.getString("emoji") ?: "🎁",
            cents = d.getLong("cents") ?: 0L,
            photo = d.getString("photo"),
            order = (d.getLong("order") ?: 0L).toInt(),
        )
    }

    fun tasks(fid: String): Flow<List<Task>> = queryFlow(family(fid).collection("tasks")) { d ->
        Task(
            id = d.id,
            title = d.getString("title") ?: "",
            detail = d.getString("detail") ?: "",
            emoji = d.getString("emoji") ?: "⭐",
            routine = d.getString("routine") ?: Routines.MORNING,
            order = (d.getLong("order") ?: 0L).toInt(),
            cents = d.getLong("cents") ?: 0L,
            kidIds = (d.get("kidIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            needsPhoto = d.getBoolean("needsPhoto") ?: false,
            example = d.getString("example"),
            voice = d.getString("voice"),
            days = d.getString("days") ?: Days.ALL,
        )
    }

    fun events(fid: String): Flow<List<FamilyEvent>> = queryFlow(family(fid).collection("events")) { d ->
        FamilyEvent(
            id = d.id,
            title = d.getString("title") ?: "",
            date = d.getString("date") ?: "",
            emoji = d.getString("emoji") ?: "📅",
            kind = runCatching { EventKind.valueOf(d.getString("kind") ?: "") }.getOrDefault(EventKind.FAMILY),
            time = d.getString("time") ?: "",
            until = d.getString("until") ?: "",
        )
    }

    fun kitchen(fid: String): Flow<List<KitchenItem>> = queryFlow(family(fid).collection("kitchen")) { d ->
        KitchenItem(
            id = d.id,
            name = d.getString("name") ?: "",
            emoji = d.getString("emoji") ?: "🍽️",
            place = d.getString("place") ?: "fridge",
            stock = runCatching { Stock.valueOf(d.getString("stock") ?: "") }.getOrDefault(Stock.FULL),
        )
    }

    fun grocery(fid: String): Flow<List<GroceryItem>> = queryFlow(family(fid).collection("grocery")) { d ->
        GroceryItem(id = d.id, name = d.getString("name") ?: "", done = d.getBoolean("done") ?: false)
    }

    fun strokes(fid: String): Flow<List<Stroke>> =
        queryFlow(family(fid).collection("strokes").orderBy("at").limitToLast(MAX_STROKES)) { d ->
            Stroke(
                id = d.id,
                colorIndex = (d.getLong("color") ?: 0L).toInt(),
                width = (d.getDouble("width") ?: 8.0).toFloat(),
                points = (d.get("points") as? List<*>)?.mapNotNull { (it as? Number)?.toFloat() } ?: emptyList(),
                at = d.getLong("at") ?: 0L,
                by = d.getString("by") ?: "",
            )
        }

    fun drawings(fid: String): Flow<List<Drawing>> =
        queryFlow(family(fid).collection("drawings").orderBy("at", Query.Direction.DESCENDING).limit(60)) { d ->
            Drawing(
                id = d.id,
                thumb = d.getString("thumb") ?: "",
                byName = d.getString("byName") ?: "",
                byColor = (d.getLong("byColor") ?: 0L).toInt(),
                at = d.getLong("at") ?: 0L,
            )
        }

    /** Today's check-offs plus anything still waiting on a parent from earlier days. */
    fun completions(fid: String, date: String): Flow<List<Completion>> =
        queryFlow(family(fid).collection("completions").whereEqualTo("date", date), ::toCompletion)

    fun pending(fid: String): Flow<List<Completion>> =
        queryFlow(family(fid).collection("completions").whereEqualTo("status", "pending"), ::toCompletion)

    fun ledger(fid: String): Flow<List<LedgerEntry>> = queryFlow(family(fid).collection("ledger")) { d ->
        LedgerEntry(
            id = d.id,
            kidId = d.getString("kidId") ?: "",
            cents = d.getLong("cents") ?: 0L,
            reason = d.getString("reason") ?: "",
            at = d.getTimestamp("at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L,
        )
    }

    private fun toCompletion(d: DocumentSnapshot) = Completion(
        id = d.id,
        taskId = d.getString("taskId") ?: "",
        kidId = d.getString("kidId") ?: "",
        date = d.getString("date") ?: "",
        status = when (d.getString("status")) {
            "approved" -> CompletionStatus.APPROVED
            "rejected" -> CompletionStatus.REJECTED
            else -> CompletionStatus.PENDING
        },
        cents = d.getLong("cents") ?: 0L,
        title = d.getString("title") ?: "",
        emoji = d.getString("emoji") ?: "⭐",
        photo = d.getString("photo"),
        photoTakenAt = d.getLong("photoTakenAt"),
        photoExifTime = d.getString("photoExifTime"),
    )

    // ---------- family setup ----------

    /** Creates the family, its join code, the parent's own profile and the starter routine. */
    suspend fun createFamily(uid: String, parentName: String, familyName: String): String {
        val fid = db.collection("families").document().id
        val code = JoinCode.generate()
        val batch = db.batch()
        batch.set(
            family(fid),
            mapOf(
                "name" to familyName,
                "joinCode" to code,
                "parentUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "seeded" to SEEDABLE,
            ),
        )
        batch.set(db.collection("joinCodes").document(code), mapOf("familyId" to fid))
        batch.set(db.collection("users").document(uid), mapOf("familyId" to fid))
        batch.set(family(fid).collection("members").document(uid), memberMap(parentName, Role.PARENT, 0, null, 0))
        var order = 0
        Routines.all.forEach { r ->
            DefaultRoutine.forRoutine(r).forEachIndexed { i, s ->
                batch.set(family(fid).collection("tasks").document(starterId(r, i)), seedMap(s, r, order++))
            }
        }
        Kitchen.starters.forEachIndexed { i, (emoji, name, place) ->
            batch.set(
                family(fid).collection("kitchen").document(starterId(KITCHEN, i)),
                mapOf("name" to name, "emoji" to emoji, "place" to place, "stock" to Stock.FULL.name),
            )
        }
        Goals.starterRewards.forEachIndexed { i, (emoji, title, cents) ->
            batch.set(
                family(fid).collection("rewards").document(),
                mapOf("title" to title, "emoji" to emoji, "cents" to cents, "photo" to null, "order" to i),
            )
        }
        batch.commit().await()
        return fid
    }

    /** Returns false if no family has that code. */
    suspend fun joinFamily(uid: String, parentName: String, rawCode: String): Boolean {
        val code = JoinCode.normalize(rawCode)
        if (code.length != 6) return false
        val fid = db.collection("joinCodes").document(code).get().await().getString("familyId") ?: return false
        val batch = db.batch()
        batch.set(family(fid).collection("joins").document(uid), mapOf("code" to code))
        batch.update(family(fid), "parentUids", FieldValue.arrayUnion(uid))
        batch.set(db.collection("users").document(uid), mapOf("familyId" to fid))
        batch.set(family(fid).collection("members").document(uid), memberMap(parentName, Role.PARENT, 1, null, 1))
        batch.commit().await()
        return true
    }

    // ---------- profiles ----------

    suspend fun addMember(fid: String, name: String, role: Role, colorIndex: Int, avatar: String?, order: Int, title: String = "") {
        family(fid).collection("members").document().set(memberMap(name, role, colorIndex, avatar, order) + ("title" to title)).await()
    }

    suspend fun setTitle(fid: String, id: String, title: String) {
        family(fid).collection("members").document(id).update("title", title).await()
    }

    suspend fun updateMember(fid: String, id: String, name: String, colorIndex: Int, avatar: String?) {
        family(fid).collection("members").document(id)
            .update(mapOf("name" to name, "colorIndex" to colorIndex, "avatar" to avatar)).await()
    }

    /** Just the picture: a photo, or "emoji:🦖" for a character. */
    suspend fun setAvatar(fid: String, id: String, avatar: String?) {
        family(fid).collection("members").document(id).update("avatar", avatar).await()
    }

    suspend fun setPin(fid: String, memberId: String, pin: String) {
        family(fid).collection("members").document(memberId)
            .update("pinHash", Pin.hash(memberId, pin)).await()
    }

    /** Archive, never delete: the kid's money history stays attached and can be restored. */
    suspend fun setArchived(fid: String, id: String, archived: Boolean) {
        family(fid).collection("members").document(id).update("archived", archived).await()
    }

    /** A new family code. The old one stops working at once. */
    suspend fun newJoinCode(fid: String, oldCode: String): String {
        val code = JoinCode.generate()
        val batch = db.batch()
        if (oldCode.isNotEmpty()) batch.delete(db.collection("joinCodes").document(oldCode))
        batch.set(db.collection("joinCodes").document(code), mapOf("familyId" to fid))
        batch.update(family(fid), "joinCode", code)
        batch.commit().await()
        return code
    }

    /**
     * Takes away another parent's access: off the parent list, their profile and join proof gone,
     * and a new family code so they can't simply join again.
     */
    suspend fun removeParent(fid: String, uid: String, oldCode: String) {
        val code = JoinCode.generate()
        val batch = db.batch()
        batch.update(family(fid), mapOf("parentUids" to FieldValue.arrayRemove(uid), "joinCode" to code))
        batch.delete(family(fid).collection("members").document(uid))
        batch.delete(family(fid).collection("joins").document(uid))
        if (oldCode.isNotEmpty()) batch.delete(db.collection("joinCodes").document(oldCode))
        batch.set(db.collection("joinCodes").document(code), mapOf("familyId" to fid))
        batch.commit().await()
    }

    /** Puts back the signed-in parent's own circle if it went missing (their money rules stay as they were). */
    suspend fun restoreParent(fid: String, uid: String, name: String, order: Int) {
        val ref = family(fid).collection("members").document(uid)
        if (ref.get().await().exists()) {
            // Their circle is there but hidden or marked wrong: make it a visible parent again,
            // keeping their name, picture and PIN.
            ref.update(mapOf("role" to "parent", "archived" to false)).await()
        } else {
            ref.set(memberMap(name, Role.PARENT, 1, null, order)).await()
        }
    }

    private fun memberMap(name: String, role: Role, colorIndex: Int, avatar: String?, order: Int) = mapOf(
        "name" to name,
        "role" to if (role == Role.PARENT) "parent" else "kid",
        "colorIndex" to colorIndex,
        "avatar" to avatar,
        "order" to order,
    )

    // ---------- rewards ----------

    suspend fun addReward(fid: String, emoji: String, title: String, cents: Long, photo: String?, order: Int) {
        family(fid).collection("rewards").document().set(
            mapOf("title" to title, "emoji" to emoji, "cents" to cents, "photo" to photo, "order" to order),
        ).await()
    }

    suspend fun addStarterRewards(fid: String, startOrder: Int) {
        val batch = db.batch()
        Goals.starterRewards.forEachIndexed { i, (emoji, title, cents) ->
            batch.set(
                family(fid).collection("rewards").document(),
                mapOf("title" to title, "emoji" to emoji, "cents" to cents, "photo" to null, "order" to startOrder + i),
            )
        }
        batch.commit().await()
    }

    suspend fun deleteReward(fid: String, id: String) {
        family(fid).collection("rewards").document(id).delete().await()
    }

    /** null clears the goal. */
    suspend fun setGoal(fid: String, kidId: String, rewardId: String?) {
        family(fid).collection("members").document(kidId).update("goalRewardId", rewardId).await()
    }

    // ---------- routine ----------

    private fun seedMap(s: DefaultRoutine.Seed, routine: String, order: Int) = mapOf(
        "title" to s.title, "detail" to s.detail, "emoji" to s.emoji,
        "routine" to routine, "order" to order, "cents" to s.cents,
        "kidIds" to emptyList<String>(), "needsPhoto" to s.photo, "days" to s.days,
    )

    suspend fun addTask(
        fid: String, routine: String, emoji: String, title: String, detail: String,
        cents: Long, needsPhoto: Boolean, kidIds: List<String>, days: String, order: Int,
    ) {
        family(fid).collection("tasks").document().set(
            mapOf(
                "title" to title, "detail" to detail, "emoji" to emoji,
                "routine" to routine, "order" to order, "cents" to cents,
                "kidIds" to kidIds, "needsPhoto" to needsPhoto, "days" to days,
            ),
        ).await()
    }

    /** Edits a step in place. Money already earned from it is untouched. */
    suspend fun updateTask(
        fid: String, id: String, emoji: String, title: String, detail: String,
        cents: Long, needsPhoto: Boolean, kidIds: List<String>, days: String,
    ) {
        family(fid).collection("tasks").document(id).update(
            mapOf(
                "title" to title, "detail" to detail, "emoji" to emoji,
                "cents" to cents, "needsPhoto" to needsPhoto, "kidIds" to kidIds, "days" to days,
            ),
        ).await()
    }

    /** Fills an empty routine with its starter steps (for families made before it existed). */
    suspend fun addRoutineStarters(fid: String, routine: String, startOrder: Int) {
        val batch = db.batch()
        DefaultRoutine.forRoutine(routine).forEachIndexed { i, s ->
            batch.set(family(fid).collection("tasks").document(starterId(routine, i)), seedMap(s, routine, startOrder + i))
        }
        batch.commit().await()
    }

    /** A parent's recorded voice for a step; null removes it. */
    suspend fun setTaskVoice(fid: String, taskId: String, aacBase64: String?) {
        family(fid).collection("tasks").document(taskId).update("voice", aacBase64).await()
    }

    /** null removes the example picture. */
    suspend fun setTaskExample(fid: String, taskId: String, jpegBase64: String?) {
        family(fid).collection("tasks").document(taskId).update("example", jpegBase64).await()
    }

    suspend fun setTaskPhoto(fid: String, taskId: String, needsPhoto: Boolean) {
        family(fid).collection("tasks").document(taskId).update("needsPhoto", needsPhoto).await()
    }

    /**
     * Families made before a feature existed get its starter content once: afternoon steps, jobs,
     * Ready to Go and the kitchen. Each is recorded in "seeded", so if a parent later deletes
     * everything on purpose it never comes back by itself.
     */
    suspend fun ensureStarters(fid: String) {
        val fam = family(fid).get().await()
        if (!fam.exists()) return
        val seeded = (fam.get("seeded") as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
        val missing = SEEDABLE.filter { it !in seeded }
        if (missing.isEmpty()) return
        // Routines first, kitchen on its own: if the kitchen rules aren't published yet, the
        // routines still go in.
        val routines = missing.filter { it in Routines.all }
        if (routines.isNotEmpty()) {
            val tasks = family(fid).collection("tasks").get().await().documents
            val have = tasks.mapNotNull { it.getString("routine") }.toSet()
            var order = (tasks.maxOfOrNull { it.getLong("order") ?: 0L } ?: 0L).toInt() + 1
            val batch = db.batch()
            for (r in routines) {
                if (r !in have) {
                    // Fixed ids: two phones doing this at once write the same documents, not twins.
                    DefaultRoutine.forRoutine(r).forEachIndexed { i, seed ->
                        batch.set(family(fid).collection("tasks").document(starterId(r, i)), seedMap(seed, r, order++))
                    }
                }
            }
            batch.update(family(fid), "seeded", FieldValue.arrayUnion(*routines.toTypedArray()))
            batch.commit().await()
        }
        if (DAYS_V1 in missing) {
            // Older families' starter steps learn which days they belong to (homework only on
            // school days, and so on), matched by their starter title. Edited steps keep theirs.
            val seeds = Routines.all.flatMap { r -> DefaultRoutine.forRoutine(r).map { (r to it.title) to it.days } }.toMap()
            val batch = db.batch()
            family(fid).collection("tasks").get().await().documents.forEach { d ->
                val days = seeds[(d.getString("routine") ?: "") to (d.getString("title") ?: "")]
                if (d.getString("days") == null && days != null && days != Days.ALL) batch.update(d.reference, "days", days)
            }
            batch.update(family(fid), "seeded", FieldValue.arrayUnion(DAYS_V1))
            batch.commit().await()
        }
        if (KITCHEN in missing) {
            val batch = db.batch()
            if (family(fid).collection("kitchen").limit(1).get().await().isEmpty) {
                Kitchen.starters.forEachIndexed { i, (emoji, name, place) ->
                    batch.set(
                        family(fid).collection("kitchen").document(starterId(KITCHEN, i)),
                        mapOf("name" to name, "emoji" to emoji, "place" to place, "stock" to Stock.FULL.name),
                    )
                }
            }
            batch.update(family(fid), "seeded", FieldValue.arrayUnion(KITCHEN))
            batch.commit().await()
        }
    }

    // ---------- family goal, teamwork, high-fives ----------

    suspend fun setGoal(fid: String, goal: TeamGoal?) {
        family(fid).update(
            "goal",
            goal?.let { mapOf("title" to it.title, "emoji" to it.emoji, "target" to it.target, "start" to it.start) },
        ).await()
    }

    suspend fun addTeamwork(fid: String, by: String, title: String, emoji: String, date: String) {
        family(fid).collection("teamwork").document().set(
            mapOf("by" to by, "title" to title, "emoji" to emoji, "date" to date, "at" to FieldValue.serverTimestamp()),
        ).await()
    }

    suspend fun sendCheer(fid: String, from: String, to: String, emoji: String) {
        family(fid).collection("cheers").document().set(
            mapOf("from" to from, "to" to to, "emoji" to emoji, "seen" to false, "at" to FieldValue.serverTimestamp()),
        ).await()
    }

    suspend fun markCheersSeen(fid: String, ids: List<String>) {
        val batch = db.batch()
        ids.forEach { batch.update(family(fid).collection("cheers").document(it), "seen", true) }
        batch.commit().await()
    }

    // ---------- weather place ----------

    suspend fun setPlace(fid: String, place: String, lat: Double, lon: Double) {
        family(fid).update(mapOf("place" to place, "latitude" to lat, "longitude" to lon)).await()
    }

    // ---------- calendar ----------

    suspend fun addEvent(fid: String, title: String, date: String, time: String, emoji: String, kind: EventKind, until: String) {
        family(fid).collection("events").document().set(
            mapOf("title" to title, "date" to date, "time" to time, "emoji" to emoji, "kind" to kind.name, "until" to until),
        ).await()
    }

    suspend fun deleteEvent(fid: String, id: String) {
        family(fid).collection("events").document(id).delete().await()
    }

    // ---------- kitchen ----------

    suspend fun addKitchenItem(fid: String, emoji: String, name: String, place: String) {
        family(fid).collection("kitchen").document().set(
            mapOf("name" to name, "emoji" to emoji, "place" to place, "stock" to Stock.FULL.name),
        ).await()
    }

    suspend fun addKitchenStarters(fid: String) {
        val batch = db.batch()
        Kitchen.starters.forEachIndexed { i, (emoji, name, place) ->
            batch.set(
                family(fid).collection("kitchen").document(starterId(KITCHEN, i)),
                mapOf("name" to name, "emoji" to emoji, "place" to place, "stock" to Stock.FULL.name),
            )
        }
        batch.commit().await()
    }

    suspend fun setStock(fid: String, id: String, stock: Stock) {
        family(fid).collection("kitchen").document(id).update("stock", stock.name).await()
    }

    suspend fun deleteKitchenItem(fid: String, id: String) {
        family(fid).collection("kitchen").document(id).delete().await()
    }

    suspend fun addGrocery(fid: String, name: String) {
        family(fid).collection("grocery").document().set(mapOf("name" to name, "done" to false)).await()
    }

    suspend fun setGroceryDone(fid: String, id: String, done: Boolean) {
        family(fid).collection("grocery").document(id).update("done", done).await()
    }

    /** After shopping: clears checked items and marks every kitchen item bought as Full again. */
    suspend fun finishShopping(fid: String, doneGrocery: List<GroceryItem>, restocked: List<KitchenItem>) {
        val batch = db.batch()
        doneGrocery.forEach { batch.delete(family(fid).collection("grocery").document(it.id)) }
        restocked.forEach { batch.update(family(fid).collection("kitchen").document(it.id), "stock", Stock.FULL.name) }
        batch.commit().await()
    }

    // ---------- drawing board ----------

    suspend fun addStroke(fid: String, colorIndex: Int, width: Float, points: List<Float>, by: String) {
        family(fid).collection("strokes").document().set(
            mapOf("color" to colorIndex, "width" to width, "points" to points, "at" to System.currentTimeMillis(), "by" to by),
        ).await()
    }

    suspend fun deleteStroke(fid: String, id: String) {
        family(fid).collection("strokes").document(id).delete().await()
    }

    /** The eraser removes whole lines it touches: clean, nothing left behind. */
    suspend fun deleteStrokes(fid: String, ids: Collection<String>) {
        ids.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(family(fid).collection("strokes").document(it)) }
            batch.commit().await()
        }
    }

    /** Undo after erasing: puts the erased lines back exactly as they were. */
    suspend fun restoreStrokes(fid: String, strokes: List<Stroke>) {
        strokes.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { s ->
                batch.set(
                    family(fid).collection("strokes").document(s.id),
                    mapOf("color" to s.colorIndex, "width" to s.width, "points" to s.points, "at" to s.at, "by" to s.by),
                )
            }
            batch.commit().await()
        }
    }

    /** Saves the board to the gallery: a small picture for the grid, the full one kept apart. */
    suspend fun saveDrawing(fid: String, thumb: String, full: String, byName: String, byColor: Int) {
        val id = family(fid).collection("drawings").document().id
        val batch = db.batch()
        batch.set(family(fid).collection("drawingImages").document(id), mapOf("image" to full))
        batch.set(
            family(fid).collection("drawings").document(id),
            mapOf("thumb" to thumb, "byName" to byName, "byColor" to byColor, "at" to System.currentTimeMillis()),
        )
        batch.commit().await()
    }

    suspend fun drawingImage(fid: String, id: String): String? =
        family(fid).collection("drawingImages").document(id).get().await().getString("image")

    suspend fun deleteDrawing(fid: String, id: String) {
        val batch = db.batch()
        batch.delete(family(fid).collection("drawings").document(id))
        batch.delete(family(fid).collection("drawingImages").document(id))
        batch.commit().await()
    }

    suspend fun clearBoard(fid: String) {
        val docs = family(fid).collection("strokes").get().await().documents
        docs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    suspend fun deleteTask(fid: String, taskId: String) {
        family(fid).collection("tasks").document(taskId).delete().await()
    }

    // ---------- the day ----------

    /**
     * Ready to Go items are simply done: nothing to approve, nothing paid. Every other step waits
     * for a parent. A step already waiting or approved is never overwritten (a stale phone can't
     * turn an approved step back into a pending one); a rejected one can be sent again.
     */
    suspend fun markDone(fid: String, kidId: String, task: Task, date: String, proof: PhotoProof?) {
        val ref = family(fid).collection("completions").document(Routine.completionId(date, kidId, task.id))
        val free = Routines.isFree(task.routine) && task.cents == 0L && proof == null
        db.runTransaction { tx ->
            val now = tx.get(ref)
            val status = now.getString("status")
            if (now.exists() && status != "rejected") return@runTransaction null
            tx.set(
                ref,
                mapOf(
                    "taskId" to task.id, "kidId" to kidId, "date" to date,
                    "status" to if (free) "approved" else "pending",
                    "cents" to if (free) 0L else task.cents, "title" to task.title, "emoji" to task.emoji,
                    "photo" to proof?.jpegBase64, "photoTakenAt" to proof?.takenAt, "photoExifTime" to proof?.exifTime,
                    "doneAt" to FieldValue.serverTimestamp(),
                ),
            )
            null
        }.await()
    }

    /** Un-checks a free checklist item. */
    suspend fun undo(fid: String, kidId: String, task: Task, date: String) {
        val ref = family(fid).collection("completions").document(Routine.completionId(date, kidId, task.id))
        // Only something still waiting (or a free checklist tick) comes back; approved pay stays.
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val status = snap.getString("status")
            if (status == "pending" || (status == "approved" && (snap.getLong("cents") ?: 0L) == 0L)) tx.delete(ref)
            null
        }.await()
    }

    /**
     * Approving pays, exactly once. A transaction re-reads each item and skips anything no longer
     * pending, so two parents tapping Approve at the same moment can't pay twice. The payment's id
     * is tied to the check-off, and the rules never let a payment be overwritten, as a second guard.
     * The proof photo is dropped once it has done its job, so storage doesn't fill up over months.
     */
    suspend fun approve(fid: String, items: List<Completion>, byUid: String) {
        if (items.isEmpty()) return
        db.runTransaction { tx ->
            // Amount, kid and title come from the stored check-off, not from what this screen loaded.
            val snaps = items.map { tx.get(family(fid).collection("completions").document(it.id)) }
            for (snap in snaps.filter { it.getString("status") == "pending" }) {
                tx.update(snap.reference, mapOf("status" to "approved", "photo" to FieldValue.delete()))
                tx.set(
                    family(fid).collection("ledger").document(Routine.paymentId(snap.id)),
                    mapOf(
                        "kidId" to (snap.getString("kidId") ?: ""), "cents" to (snap.getLong("cents") ?: 0L),
                        "reason" to (snap.getString("title") ?: "").take(80),
                        "completionId" to snap.id, "byUid" to byUid, "at" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            null
        }.await()
    }

    /** Only a step still waiting can be sent back; an approved one stays approved. */
    suspend fun reject(fid: String, c: Completion) {
        val ref = family(fid).collection("completions").document(c.id)
        db.runTransaction { tx ->
            if (tx.get(ref).getString("status") == "pending") {
                tx.update(ref, mapOf("status" to "rejected", "photo" to FieldValue.delete()))
            }
            null
        }.await()
    }

    /** Spending is a negative entry, a bonus a positive one. Nothing is ever edited or deleted. */
    suspend fun addLedgerEntry(fid: String, kidId: String, cents: Long, reason: String, byUid: String) {
        family(fid).collection("ledger").document().set(
            mapOf(
                "kidId" to kidId, "cents" to cents, "reason" to reason.take(80),
                "byUid" to byUid, "at" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    // ---------- plumbing ----------

    private fun <T> docFlow(
        ref: com.google.firebase.firestore.DocumentReference,
        map: (DocumentSnapshot?) -> T,
    ): Flow<T> = callbackFlow {
        val reg = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "listen ${ref.path} failed", err)
                onListenError(err)
                return@addSnapshotListener
            }
            trySend(map(snap))
        }
        awaitClose { reg.remove() }
    }

    private fun <T> queryFlow(query: Query, map: (DocumentSnapshot) -> T): Flow<List<T>> = callbackFlow {
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "query failed", err)
                onListenError(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents?.map(map) ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    private companion object {
        const val TAG = "FamilyRepository"
        const val MAX_STROKES = 600L
        const val KITCHEN = "kitchen"
        fun starterId(group: String, i: Int) = "starter_${group}_$i"
        const val DAYS_V1 = "days1"
        val SEEDABLE = Routines.all + KITCHEN + DAYS_V1
    }
}
