package com.merino.ddfilms.model

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

@Parcelize
data class PersonDetails(
    var id: Int = 0,
    var name: String? = null,
    var biography: String? = null,
    var birthday: String? = null,
    var deathday: String? = null,
    var gender: Int = 0,
    var homepage: String? = null,
    @SerializedName("imdb_id") var imdbId: String? = null,
    @SerializedName("known_for_department") var knownForDepartment: String? = null,
    @SerializedName("place_of_birth") var placeOfBirth: String? = null,
    var popularity: Double = 0.0,
    @SerializedName("profile_path") var profilePath: String? = null,
    @SerializedName("also_known_as") var alsoKnownAs: List<String>? = null,
    @SerializedName("movie_credits") var movieCredits: PersonMovieCredits? = null,
    var images: PersonImages? = null,
    @SerializedName("external_ids") var externalIds: PersonExternalIds? = null
) : Parcelable

@Parcelize
data class PersonMovieCredits(
    var cast: List<PersonCastCredit>? = null,
    var crew: List<PersonCrewCredit>? = null
) : Parcelable

@Parcelize
data class PersonCastCredit(
    var id: Int = 0,
    var title: String? = null,
    @SerializedName("original_title") var originalTitle: String? = null,
    var overview: String? = null,
    @SerializedName("poster_path") var posterPath: String? = null,
    @SerializedName("backdrop_path") var backdropPath: String? = null,
    @SerializedName("release_date") var releaseDate: String? = null,
    @SerializedName("vote_average") var voteAverage: Double = 0.0,
    @SerializedName("vote_count") var voteCount: Int = 0,
    var popularity: Double = 0.0,
    var adult: Boolean = false,
    var video: Boolean = false,
    @SerializedName("original_language") var originalLanguage: String? = null,
    @SerializedName("genre_ids") var genreIds: ArrayList<Int>? = null,
    @SerializedName("credit_id") var creditId: String? = null,
    var character: String? = null,
    var order: Int = Int.MAX_VALUE
) : Parcelable {
    fun toMovie(): Movie = Movie(
        adult = adult,
        backdropPath = backdropPath,
        genreIds = genreIds?.let { ArrayList(it) },
        id = id,
        originalLanguage = originalLanguage,
        originalTitle = originalTitle,
        overview = overview,
        popularity = popularity,
        posterPath = posterPath,
        releaseDate = releaseDate,
        title = title ?: originalTitle,
        video = video,
        voteAverage = voteAverage,
        voteCount = voteCount
    )
}

@Parcelize
data class PersonCrewCredit(
    var id: Int = 0,
    var title: String? = null,
    @SerializedName("original_title") var originalTitle: String? = null,
    var overview: String? = null,
    @SerializedName("poster_path") var posterPath: String? = null,
    @SerializedName("backdrop_path") var backdropPath: String? = null,
    @SerializedName("release_date") var releaseDate: String? = null,
    @SerializedName("vote_average") var voteAverage: Double = 0.0,
    @SerializedName("vote_count") var voteCount: Int = 0,
    var popularity: Double = 0.0,
    var adult: Boolean = false,
    var video: Boolean = false,
    @SerializedName("original_language") var originalLanguage: String? = null,
    @SerializedName("genre_ids") var genreIds: ArrayList<Int>? = null,
    @SerializedName("credit_id") var creditId: String? = null,
    var department: String? = null,
    var job: String? = null
) : Parcelable {
    fun toMovie(): Movie = Movie(
        adult = adult,
        backdropPath = backdropPath,
        genreIds = genreIds?.let { ArrayList(it) },
        id = id,
        originalLanguage = originalLanguage,
        originalTitle = originalTitle,
        overview = overview,
        popularity = popularity,
        posterPath = posterPath,
        releaseDate = releaseDate,
        title = title ?: originalTitle,
        video = video,
        voteAverage = voteAverage,
        voteCount = voteCount
    )
}

@Parcelize
data class PersonImages(
    var profiles: List<PersonImage>? = null
) : Parcelable

@Parcelize
data class PersonImage(
    @SerializedName("file_path") var filePath: String? = null,
    @SerializedName("aspect_ratio") var aspectRatio: Double = 0.0,
    var height: Int = 0,
    var width: Int = 0,
    @SerializedName("vote_average") var voteAverage: Double = 0.0,
    @SerializedName("vote_count") var voteCount: Int = 0
) : Parcelable

@Parcelize
data class PersonExternalIds(
    @SerializedName("imdb_id") var imdbId: String? = null,
    @SerializedName("instagram_id") var instagramId: String? = null,
    @SerializedName("twitter_id") var twitterId: String? = null,
    @SerializedName("facebook_id") var facebookId: String? = null,
    @SerializedName("tiktok_id") var tiktokId: String? = null,
    @SerializedName("youtube_id") var youtubeId: String? = null,
    @SerializedName("wikidata_id") var wikidataId: String? = null
) : Parcelable
