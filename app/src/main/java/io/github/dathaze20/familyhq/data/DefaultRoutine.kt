package io.github.dathaze20.familyhq.data

/**
 * The starter morning routine a new family gets. Parents change all of it from the Routine tab:
 * titles, order, amounts, and which kid each task belongs to.
 */
object DefaultRoutine {

    data class Seed(val emoji: String, val title: String, val detail: String, val cents: Long)

    val morning = listOf(
        Seed("🛏️", "Make your bed", "Pull the blanket up flat and put the pillow at the top.", 25),
        Seed("🪥", "Brush your teeth", "Two minutes. Top, bottom, front and back.", 25),
        Seed("🧼", "Wash your face", "Warm water and soap, then dry off with your towel.", 25),
        Seed("🦶", "Wash your feet", "Soap between the toes, rinse, and dry them all the way.", 25),
        Seed("🥣", "Eat breakfast", "Eat before you get dressed so your clothes stay clean.", 25),
        Seed("👕", "Shirt on", "Tag in the back, logo in the front. Check it is not inside out.", 25),
        Seed("👖", "Pants on", "Zipper in the front, button closed.", 25),
        Seed("🧦", "Socks on", "Both socks, all the way up. Bonus money for this one.", 50),
        Seed("👟", "Sneakers on and tied", "Both shoes on the right feet, laces tied tight.", 25),
        Seed("🧹", "Floor check", "Nothing on the floor. Toys and clothes put away.", 25),
    )
}
