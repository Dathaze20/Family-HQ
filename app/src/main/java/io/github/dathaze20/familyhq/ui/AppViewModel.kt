package io.github.dathaze20.familyhq.ui

import android.app.Activity
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import io.github.dathaze20.familyhq.FamilyHqApp
import io.github.dathaze20.familyhq.auth.GoogleSignIn
import io.github.dathaze20.familyhq.data.Completion
import io.github.dathaze20.familyhq.data.RadioMessage
import io.github.dathaze20.familyhq.data.EventKind
import io.github.dathaze20.familyhq.data.FamilyEvent
import io.github.dathaze20.familyhq.data.GroceryItem
import io.github.dathaze20.familyhq.data.KitchenItem
import io.github.dathaze20.familyhq.data.PhotoProof
import io.github.dathaze20.familyhq.data.Stock
import io.github.dathaze20.familyhq.data.Stroke
import io.github.dathaze20.familyhq.data.Weather
import io.github.dathaze20.familyhq.data.WeatherClient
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
import kotlinx.coroutines.flow.distinctUntilChanged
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
    data class Mission(val kidId: String, val routine: String) : Screen
    data class Goals(val kidId: String) : Screen
    data class Parent(val memberId: String) : Screen

    /** Shared rooms. [back] is where the back arrow returns; [parent] unlocks editing. */
    data class Calendar(val back: Screen, val parent: Boolean) : Screen
    data class Weather(val back: Screen) : Screen
    data class Walkie(val back: Screen) : Screen
    data class Kitchen(val back: Screen, val parent: Boolean) : Screen
    data class Draw(val back: Screen, val parent: Boolean) : Screen
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {

    val firebaseReady = FamilyHqApp.firebaseReady

    private val repo: FamilyRepository? =
        if (firebaseReady) {
            FamilyRepository(FirebaseFirestore.getInstance()) { e ->
                // Say it once, plainly, instead of quietly showing old numbers.
                if (_message.value == null) _message.value = listenErrorText(e)
            }
        } else {
            null
        }
    private val auth: FirebaseAuth? = if (firebaseReady) FirebaseAuth.getInstance() else null

    private val _uid = MutableStateFlow(auth?.currentUser?.uid)
    val uid: StateFlow<String?> = _uid.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { _uid.value = it.currentUser?.uid }

    init {
        auth?.addAuthStateListener(authListener)
    }

    private val _today = MutableStateFlow(LocalDate.now().toString())
    val today: StateFlow<String> = _today.asStateFlow()

    /** Called on every resume, every minute, and before each check-off, so midnight always rolls over. */
    fun refreshDay() {
        val d = LocalDate.now().toString()
        if (_today.value != d) _today.value = d
    }

    init {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(60_000)
                refreshDay()
            }
        }
    }

    // ---------- connection ----------

    private val _online = MutableStateFlow(true)

    /** False while the phone has no internet. Changes still save and sync when it's back. */
    val online: StateFlow<Boolean> = _online.asStateFlow()

    init {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        if (cm != null) {
            _online.value = cm.activeNetwork != null
            runCatching {
                cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) { _online.value = true }
                    override fun onLost(network: android.net.Network) { _online.value = cm.activeNetwork != null && cm.activeNetwork != network }
                })
            }
        }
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
    /** Everyone, including archived profiles (shown only in Family, for restoring). */
    val allMembers: StateFlow<List<Member>> = perFamily(emptyList()) { r, f -> r.members(f) }
    val members: StateFlow<List<Member>> = allMembers.map { all -> all.filter { !it.archived } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tasks: StateFlow<List<Task>> = perFamily(emptyList()) { r, f -> r.tasks(f) }
    val pending: StateFlow<List<Completion>> = perFamily(emptyList()) { r, f -> r.pending(f) }

    init {
        // While the app is alive in the background, ping a parent the moment a job is waiting.
        viewModelScope.launch {
            combine(pending, allMembers) { p, m -> p to m }.collect { (p, m) ->
                if (familyId.value.isNullOrEmpty()) return@collect
                val names = m.associate { it.id to it.name }
                io.github.dathaze20.familyhq.JobAlerts.onWaiting(
                    getApplication(),
                    p.map { io.github.dathaze20.familyhq.JobAlerts.Waiting(it.id, names[it.kidId] ?: "A kid", it.title, it.emoji) },
                )
            }
        }
    }
    val ledger: StateFlow<List<LedgerEntry>> = perFamily(emptyList()) { r, f -> r.ledger(f) }
    val rewards: StateFlow<List<Reward>> = perFamily(emptyList()) { r, f -> r.rewards(f) }
    val events: StateFlow<List<FamilyEvent>> = perFamily(emptyList()) { r, f -> r.events(f) }
    val kitchen: StateFlow<List<KitchenItem>> = perFamily(emptyList()) { r, f -> r.kitchen(f) }
    val grocery: StateFlow<List<GroceryItem>> = perFamily(emptyList()) { r, f -> r.grocery(f) }
    val strokes: StateFlow<List<Stroke>> = perFamily(emptyList()) { r, f -> r.strokes(f) }
    /** Check-offs and parents' jobs since the family goal started; empty when there's no goal. */
    val goalCompletions: StateFlow<List<Completion>> = family.map { it?.goal?.start }.distinctUntilChanged()
        .flatMapLatest { start ->
            val f = familyId.value
            if (start.isNullOrEmpty() || f.isNullOrEmpty() || repo == null) flowOf(emptyList()) else repo.completionsSince(f, start)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val teamwork: StateFlow<List<io.github.dathaze20.familyhq.data.TeamworkEntry>> = family.map { it?.goal?.start }.distinctUntilChanged()
        .flatMapLatest { start ->
            val f = familyId.value
            if (start.isNullOrEmpty() || f.isNullOrEmpty() || repo == null) flowOf(emptyList()) else repo.teamwork(f, start)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val cheers: StateFlow<List<io.github.dathaze20.familyhq.data.Cheer>> = perFamily(emptyList()) { r, f -> r.cheers(f) }

    fun setGoal(goal: io.github.dathaze20.familyhq.data.TeamGoal?) = familyWork { r, f -> r.setGoal(f, goal) }

    fun addTeamwork(by: String, title: String, emoji: String) = familyWork { r, f ->
        refreshDay()
        r.addTeamwork(f, by, title, emoji, _today.value)
    }

    fun sendCheer(from: String, to: String, emoji: String) = familyWork { r, f -> r.sendCheer(f, from, to, emoji) }

    fun markCheersSeen(ids: List<String>) = familyWork { r, f -> r.markCheersSeen(f, ids) }

    // ---------- walkie-talkie ----------

    /** This phone's own id, so it doesn't play back its own messages. */
    val deviceId: String = getApplication<Application>().getSharedPreferences("family_hq_device", android.content.Context.MODE_PRIVATE).let { p ->
        p.getString("id", null) ?: java.util.UUID.randomUUID().toString().also { p.edit().putString("id", it).apply() }
    }

    val radio: StateFlow<List<RadioMessage>> = perFamily(emptyList()) { r, f -> r.radio(f).map { l -> l.sortedBy { it.at } } }

    fun sendRadio(from: String, name: String, clip: String) = familyWork { r, f -> r.sendRadio(f, from, name, clip, deviceId) }

    init {
        // Clear walkie messages older than a day, and ping when one arrives with the app in the background.
        viewModelScope.launch {
            radio.collect { list ->
                val old = list.filter { System.currentTimeMillis() - it.at > 24L * 60 * 60 * 1000 }.map { it.id }
                if (old.isNotEmpty()) familyWork { r, f -> r.deleteRadio(f, old) }
                io.github.dathaze20.familyhq.JobAlerts.onRadio(getApplication(), list.filter { it.device != deviceId })
            }
        }
    }

    val drawings: StateFlow<List<io.github.dathaze20.familyhq.data.Drawing>> = perFamily(emptyList()) { r, f -> r.drawings(f) }

    // ---------- the phone's own calendar ----------

    private val _phoneEvents = MutableStateFlow<List<FamilyEvent>>(emptyList())

    /** Events from the calendars a parent picked on this phone (Samsung, Google...). */
    val phoneEvents: StateFlow<List<FamilyEvent>> = _phoneEvents.asStateFlow()

    private val _phoneCalendarIds = MutableStateFlow(
        app.getSharedPreferences("familyhq", android.content.Context.MODE_PRIVATE)
            .getStringSet("phone_calendars", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet(),
    )
    val phoneCalendarIds: StateFlow<Set<Long>> = _phoneCalendarIds.asStateFlow()

    private var phoneMonth: LocalDate = LocalDate.now().withDayOfMonth(1)

    fun setPhoneCalendars(ids: Set<Long>) {
        _phoneCalendarIds.value = ids
        getApplication<Application>().getSharedPreferences("familyhq", android.content.Context.MODE_PRIVATE)
            .edit().putStringSet("phone_calendars", ids.map { it.toString() }.toSet()).apply()
        loadPhoneEvents(phoneMonth)
    }

    /** Loads a little around [month] so the days spilling in from next to it show too. */
    fun loadPhoneEvents(month: LocalDate = phoneMonth) {
        phoneMonth = month.withDayOfMonth(1)
        val ids = _phoneCalendarIds.value
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _phoneEvents.value = withContext(Dispatchers.IO) {
                PhoneCalendar.events(ctx, ids, phoneMonth.minusMonths(1), phoneMonth.plusMonths(2))
            }
        }
    }

    /** False on weekends, closing holidays, any "Day off" on the calendar (like winter break), and
     *  "no school" days on the phone's own calendar. */
    val schoolDay: StateFlow<Boolean> = combine(_today, events, _phoneEvents) { d, e, p ->
        val noSchool = p.filter { io.github.dathaze20.familyhq.data.EventEmoji.guess(it.title) == "🎉" }
            .map { it.copy(kind = EventKind.DAY_OFF) }
        io.github.dathaze20.familyhq.data.SchoolDays.isSchoolDay(LocalDate.parse(d), e + noSchool)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // ---------- weather ----------

    private val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather.asStateFlow()

    /** Refreshes at most every half hour, and right away when the place changes. */
    fun refreshWeather(force: Boolean = false) {
        val f = family.value ?: return
        val lat = f.latitude ?: return
        val lon = f.longitude ?: return
        val w = _weather.value
        if (!force && w != null && System.currentTimeMillis() - w.fetchedAt < WEATHER_INTERVAL_MS) return
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { WeatherClient.today(lat, lon) } }
                .onSuccess { _weather.value = it }
        }
    }

    init {
        // Once per launch: fill in starter content that older families are missing.
        viewModelScope.launch {
            familyId.collect { fid ->
                if (!fid.isNullOrEmpty()) {
                    runCatching { repo?.ensureStarters(fid) }
                        .onFailure { Log.w("FamilyHQ", "starter fill-in failed", it) }
                }
            }
        }
        viewModelScope.launch {
            family.map { it?.latitude to it?.longitude }.collect { (lat, _) -> if (lat != null) refreshWeather(force = true) }
        }
    }

    fun setPlace(query: String) {
        val f = familyId.value?.takeIf { it.isNotEmpty() } ?: return
        val r = repo ?: return
        viewModelScope.launch {
            val place = runCatching { withContext(Dispatchers.IO) { WeatherClient.findPlace(query) } }.getOrNull()
            if (place == null) {
                _message.value = "Couldn't find \"$query\". Try a city name or ZIP code."
            } else {
                runCatching { r.setPlace(f, place.name, place.latitude, place.longitude) }
                    .onSuccess { _message.value = "Weather set to ${place.name}." }
                    .onFailure { _message.value = it.message ?: "Could not save." }
            }
        }
    }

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

    /** The parent whose area is open, so shared rooms can lead back to it. */
    fun currentParentId(): String = (_screen.value as? Screen.Parent)?.memberId ?: ""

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

    /** The Google account this phone is signed in with, to show when parent circles go missing. */
    fun myEmail(): String = auth?.currentUser?.email ?: ""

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

    /** A parent who shares this phone instead of signing in on their own (PIN-protected like any parent). */
    fun addParent(name: String, colorIndex: Int, avatar: String?, title: String) = familyWork { r, f ->
        r.addMember(f, name.trim(), Role.PARENT, colorIndex, avatar, members.value.size, title)
    }

    /** The signed-in parent has no circle on the home screen: make theirs again. */
    fun restoreMyCircle() = familyWork { r, f ->
        val u = _uid.value ?: return@familyWork
        r.restoreParent(f, u, myName(), allMembers.value.size)
    }

    fun setTitle(id: String, title: String) = familyWork { r, f -> r.setTitle(f, id, title) }

    fun addKid(name: String, colorIndex: Int, avatar: String?) = familyWork { r, f ->
        r.addMember(f, name.trim(), Role.KID, colorIndex, avatar, members.value.size)
    }

    fun updateMember(id: String, name: String, colorIndex: Int, avatar: String?) = familyWork { r, f ->
        r.updateMember(f, id, name.trim(), colorIndex, avatar)
    }

    fun setAvatar(id: String, avatar: String?) = familyWork { r, f -> r.setAvatar(f, id, avatar) }

    fun archiveMember(id: String, archived: Boolean = true) = familyWork { r, f -> r.setArchived(f, id, archived) }

    fun newJoinCode() = familyWork { r, f ->
        r.newJoinCode(f, family.value?.joinCode ?: "")
        _message.value = "New family code made. The old one no longer works."
    }

    fun removeParent(uid: String) = familyWork { r, f ->
        r.removeParent(f, uid, family.value?.joinCode ?: "")
        _message.value = "Removed. They can't see the family anymore, and the family code changed."
    }

    // ---------- PIN lockout ----------

    /** Milliseconds until the PIN pad unlocks again, 0 if open. */
    fun pinLockedFor(): Long = (prefs.getLong(KEY_PIN_LOCK, 0) - System.currentTimeMillis()).coerceAtLeast(0)

    /** Five wrong PINs lock the pad for 30 seconds, then twice as long each time after that. */
    fun pinResult(ok: Boolean) {
        if (ok) {
            prefs.edit().putInt(KEY_PIN_FAILS, 0).putInt(KEY_PIN_LOCKS, 0).apply()
            return
        }
        val fails = prefs.getInt(KEY_PIN_FAILS, 0) + 1
        if (fails >= 5) {
            val locks = prefs.getInt(KEY_PIN_LOCKS, 0)
            val wait = 30_000L shl locks.coerceAtMost(6)
            prefs.edit().putInt(KEY_PIN_FAILS, 0).putInt(KEY_PIN_LOCKS, locks + 1)
                .putLong(KEY_PIN_LOCK, System.currentTimeMillis() + wait).apply()
            _message.value = "Too many tries. Locked for ${wait / 1000} seconds."
        } else {
            prefs.edit().putInt(KEY_PIN_FAILS, fails).apply()
        }
    }

    fun setPin(memberId: String, pin: String) = familyWork { r, f ->
        r.setPin(f, memberId, pin)
        _message.value = "PIN saved."
    }

    // ---------- routine ----------

    fun addTask(routine: String, emoji: String, title: String, detail: String, cents: Long, needsPhoto: Boolean, kidIds: List<String>, days: String) =
        familyWork { r, f ->
            r.addTask(f, routine, emoji.ifBlank { "⭐" }, title.trim(), detail.trim(), cents, needsPhoto, kidIds, days, nextOrder())
        }

    fun updateTask(id: String, emoji: String, title: String, detail: String, cents: Long, needsPhoto: Boolean, kidIds: List<String>, days: String) =
        familyWork { r, f -> r.updateTask(f, id, emoji.ifBlank { "⭐" }, title.trim(), detail.trim(), cents, needsPhoto, kidIds, days) }

    fun setTaskVoice(id: String, aacBase64: String?) = familyWork { r, f -> r.setTaskVoice(f, id, aacBase64) }

    private fun nextOrder() = (tasks.value.maxOfOrNull { it.order } ?: -1) + 1

    fun addRoutineStarters(routine: String) = familyWork { r, f -> r.addRoutineStarters(f, routine, nextOrder()) }

    fun setTaskExample(id: String, jpegBase64: String?) = familyWork { r, f -> r.setTaskExample(f, id, jpegBase64) }

    fun setTaskPhoto(id: String, needsPhoto: Boolean) = familyWork { r, f -> r.setTaskPhoto(f, id, needsPhoto) }

    fun deleteTask(id: String) = familyWork { r, f -> r.deleteTask(f, id) }

    fun markDone(kidId: String, task: Task, proof: PhotoProof? = null) =
        familyWork { r, f ->
            refreshDay()
            r.markDone(f, kidId, task, _today.value, proof)
        }

    fun undo(kidId: String, task: Task) = familyWork { r, f -> r.undo(f, kidId, task, _today.value) }

    // ---------- calendar ----------

    fun addEvent(title: String, date: String, time: String, emoji: String, kind: EventKind, until: String = "") = familyWork { r, f ->
        r.addEvent(f, title.trim(), date, time.trim(), emoji.ifBlank { "📅" }, kind, until)
    }

    fun deleteEvent(id: String) = familyWork { r, f -> r.deleteEvent(f, id) }

    // ---------- kitchen ----------

    fun addKitchenItem(emoji: String, name: String, place: String) = familyWork { r, f ->
        r.addKitchenItem(f, emoji.ifBlank { "🍽️" }, name.trim(), place)
    }

    fun addKitchenStarters() = familyWork { r, f -> r.addKitchenStarters(f) }

    fun setStock(id: String, stock: Stock) = familyWork { r, f -> r.setStock(f, id, stock) }

    fun deleteKitchenItem(id: String) = familyWork { r, f -> r.deleteKitchenItem(f, id) }

    fun addGrocery(name: String) = familyWork { r, f -> r.addGrocery(f, name.trim()) }

    fun setGroceryDone(id: String, done: Boolean) = familyWork { r, f -> r.setGroceryDone(f, id, done) }

    fun finishShopping(restocked: List<KitchenItem>) = familyWork { r, f ->
        r.finishShopping(f, grocery.value.filter { it.done }, restocked)
    }

    // ---------- drawing board ----------

    fun addStroke(colorIndex: Int, width: Float, points: List<Float>, by: String) = familyWork { r, f ->
        r.addStroke(f, colorIndex, width, points, by)
    }

    fun deleteStroke(id: String) = familyWork { r, f -> r.deleteStroke(f, id) }

    fun eraseStrokes(ids: Collection<String>) = familyWork { r, f -> r.deleteStrokes(f, ids) }

    fun restoreStrokes(strokes: List<Stroke>) = familyWork { r, f -> r.restoreStrokes(f, strokes) }

    fun saveDrawing(thumb: String, full: String, byName: String, byColor: Int, onSaved: () -> Unit) = familyWork { r, f ->
        r.saveDrawing(f, thumb, full, byName, byColor)
        onSaved()
    }

    fun deleteDrawing(id: String) = familyWork { r, f -> r.deleteDrawing(f, id) }

    suspend fun drawingImage(id: String): String? {
        val r = repo ?: return null
        val f = familyId.value?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { r.drawingImage(f, id) }.getOrNull()
    }

    fun clearBoard() = familyWork { r, f -> r.clearBoard(f) }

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

    /** [onPaid] runs only after the payment is really saved, so the celebration never lies. */
    fun approve(items: List<Completion>, onPaid: () -> Unit = {}) = familyWork { r, f ->
        r.approve(f, items, _uid.value ?: "")
        onPaid()
    }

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
        if (force) _update.value = UpdateState.Checking
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { updater.check(AppUpdater.GITHUB_REPO) }
            // A quiet check only ever shows a found update, and not one dismissed in the last day
            // (the same rule as My Music and PocketPad). Pressing the button always shows the answer.
            val hidden = result is UpdateState.Available && !force &&
                prefs.getString(KEY_DISMISSED, null) == result.update.versionName &&
                System.currentTimeMillis() - prefs.getLong(KEY_DISMISSED_AT, 0) < DAY_MS
            _update.value = if (!force && (result !is UpdateState.Available || hidden)) UpdateState.Idle else result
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
        (_update.value as? UpdateState.Available)?.let {
            prefs.edit().putString(KEY_DISMISSED, it.update.versionName).putLong(KEY_DISMISSED_AT, System.currentTimeMillis()).apply()
        }
        _update.value = UpdateState.Idle
    }

    private val prefs = app.getSharedPreferences("familyhq", android.content.Context.MODE_PRIVATE)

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
        const val WEATHER_INTERVAL_MS = 30 * 60 * 1000L
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val KEY_DISMISSED = "update_dismissed_version"
        const val KEY_DISMISSED_AT = "update_dismissed_at"
        const val KEY_PIN_FAILS = "pin_fails"
        const val KEY_PIN_LOCKS = "pin_locks"
        const val KEY_PIN_LOCK = "pin_locked_until"

        fun listenErrorText(e: Exception): String {
            val m = e.message ?: ""
            return when {
                "PERMISSION_DENIED" in m || "permission" in m.lowercase() ->
                    "Firebase blocked part of the app. Publish the newest firestore.rules in the Firebase console."
                else -> "Lost the connection to the family data. It will catch up when it can."
            }
        }
    }

    override fun onCleared() {
        auth?.removeAuthStateListener(authListener)
    }
}
