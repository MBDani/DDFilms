package com.merino.ddfilms.model

data class PersonAward(
    val title: String,
    val year: Int? = null,
    val workTitle: String? = null,
    val workTmdbId: Int? = null,
    val isOscar: Boolean = false,
    val isMajorAward: Boolean = false,
    val isCareerAward: Boolean = false
)
