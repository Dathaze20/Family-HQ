package io.github.dathaze20.familyhq.data

/**
 * The starter morning routine a new family gets. Parents change all of it from the Routine tab:
 * titles, order, amounts, and which kid each task belongs to.
 */
object DefaultRoutine {

    data class Seed(val emoji: String, val title: String, val detail: String, val cents: Long, val photo: Boolean = false, val days: String = Days.ALL)

    val morning = listOf(
        Seed("🛏️", "Make your bed", "Pull the blanket up flat and put the pillow at the top.", 25, photo = true),
        Seed("🪥", "Brush your teeth", "Two minutes. Top, bottom, front and back.", 25),
        Seed("🧼", "Wash your face", "Warm water and soap, then dry off with your towel.", 25),
        Seed("🦶", "Wash your feet", "Soap between the toes, rinse, and dry them all the way.", 25),
        Seed("🥣", "Eat breakfast", "Eat before you get dressed so your clothes stay clean.", 25),
        Seed("👕", "Shirt on", "Tag in the back, logo in the front. Check it is not inside out.", 25),
        Seed("👖", "Pants on", "Zipper in the front, button closed.", 25),
        Seed("🧦", "Socks on", "Both socks, all the way up. Bonus money for this one.", 50),
        Seed("👟", "Sneakers on and tied", "Both shoes on the right feet, laces tied tight.", 25, photo = true, days = Days.SCHOOL),
        Seed("🧹", "Floor check", "Nothing on the floor. Toys and clothes put away.", 25, photo = true),
    )

    val afternoon = listOf(
        Seed("🧥", "Coat and shoes away", "Hang up your coat and put your shoes by the door.", 25, days = Days.SCHOOL),
        Seed("🍎", "Snack and water", "Eat your snack and drink some water before homework.", 0),
        Seed("📚", "Homework done", "Finish every page. Take a photo of it when you are done.", 50, photo = true, days = Days.SCHOOL),
        Seed("🎒", "Pack your backpack", "Homework folder, books and anything that needs signing.", 25, days = Days.SCHOOL),
    )

    val jobs = listOf(
        Seed("🐱", "Feed the cat", "Fill the food bowl and give fresh water.", 25),
        Seed("🐦", "Feed the birds", "Fill the bird feeder.", 25),
        Seed("🚪", "Clean the closet", "Clothes hung up, shoes lined up, nothing on the floor.", 100, photo = true),
    )

    /** Ready to Go pays nothing: it is about leaving the house with everything. */
    val ready = listOf(
        Seed("🎒", "Backpack", "", 0, days = Days.SCHOOL),
        Seed("📁", "Homework folder", "", 0, days = Days.SCHOOL),
        Seed("💧", "Water bottle", "", 0),
        Seed("🧃", "Juice", "", 0),
        Seed("🍪", "Snacks", "", 0),
        Seed("🧢", "Hat", "", 0),
        Seed("🧥", "Coat", "", 0),
    )

    /** Ideas for days off. Kids pick what they feel like; nothing is required or paid. */
    val fun_ = listOf(
        Seed("🧱", "Build something", "Legos, blocks, a fort. Show someone when it's done.", 0, days = Days.HOME),
        Seed("🎲", "Game with the family", "Board game, cards or a video game together.", 0, days = Days.HOME),
        Seed("🍪", "Cook or bake with a parent", "Pick something to make together.", 0, days = Days.HOME),
        Seed("🚲", "Play outside", "Bike, scooter, ball, or snow if there is some.", 0, days = Days.HOME),
        Seed("🎨", "Draw on the board", "Make something on the Drawing Board for the family.", 0, days = Days.HOME),
        Seed("📖", "Read a book", "On your own or with Mom or Dad.", 0, days = Days.HOME),
        Seed("🎬", "Movie time", "Pick a movie and get snacks.", 0, days = Days.HOME),
        Seed("💃", "Dance party", "Put on music and dance.", 0, days = Days.HOME),
    )

    fun forRoutine(r: String) = when (r) {
        Routines.MORNING -> morning
        Routines.AFTERNOON -> afternoon
        Routines.JOBS -> jobs
        Routines.READY -> ready
        Routines.FUN -> fun_
        else -> emptyList()
    }
}
