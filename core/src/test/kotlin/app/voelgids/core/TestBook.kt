package app.voelgids.core

import java.io.File

/** The real data files the app ships. */
val book: BirdBook by lazy {
    val dir = File(System.getProperty("voelgids.data"))
    BirdBook.load { File(dir, it).readText() }
}

fun bird(af: String) = book.birds.single { it.names.af == af }
val List<Bird>.names get() = map { it.names.af }
