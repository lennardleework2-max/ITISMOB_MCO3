package com.trashtotreasure.app.data

/** The item being submitted while the user goes through the 4 submit screens. */
object Draft {
    var name = ""
    var category = ""
    var condition = "Good"
    var isFashion = false
    var route = Route.RECYCLE

    /** Dummy "AI" suggestion based on the condition. */
    fun suggestedRoute(): Route = when (condition) {
        "New", "Like new" -> Route.RESALE
        "Broken" -> Route.RECYCLE
        else -> if (isFashion) Route.DONATE else Route.RECYCLE
    }
}
