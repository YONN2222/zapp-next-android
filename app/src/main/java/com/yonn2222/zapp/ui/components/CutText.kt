package com.yonn2222.zapp.ui.components

private val lineBreaks = "\\s+".toRegex()

/** For texts that are cut off after a few lines: empty lines would take the room of the text. */
fun String.inOneParagraph(): String = trim().replace(lineBreaks, " ")
