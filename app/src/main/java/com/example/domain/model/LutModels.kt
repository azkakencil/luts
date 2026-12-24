package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class LutCategory(val labelId: String, val labelEn: String) {
    CINEMATIC("Sinematik", "Cinematic"),
    TEAL_ORANGE("Teal & Orange", "Teal & Orange"),
    FILM_VINTAGE("Film Vintage", "Vintage Film"),
    MOODY("Moody", "Moody"),
    PASTEL("Pastel", "Pastel"),
    TRAVEL("Travel", "Travel"),
    PORTRAIT("Potret & Kulit", "Portrait & Skin"),
    FOOD("Makanan", "Food"),
    NIGHT_NEON("Malam & Neon", "Night & Neon"),
    BLACK_WHITE("Hitam Putih", "Black & White"),
    WEDDING("Wedding", "Wedding"),
    NATURE("Alam", "Nature"),
    URBAN("Urban", "Urban"),
    LOG_TO_REC709("Log ke Rec.709", "Log to Rec.709");

    fun label(isIndonesian: Boolean): String = if (isIndonesian) labelId else labelEn
}

enum class LutFormat(val extension: String, val mimeType: String) {
    CUBE(".cube", "application/octet-stream"),
    HALD_PNG(".png", "image/png")
}

enum class InputProfile(val labelId: String, val labelEn: String) {
    STANDARD("Standar", "Standard"),
    LOG("Log", "Log");

    fun label(isIndonesian: Boolean): String = if (isIndonesian) labelId else labelEn
}

enum class SampleScene { PORTRAIT, LANDSCAPE, FOOD, NIGHT }

enum class LutSortOrder { POPULAR, NEWEST, NAME }

enum class DownloadStatus { IDLE, QUEUED, DOWNLOADING, COMPLETED, FAILED, CANCELLED }

@Immutable
data class LutRecipe(
    val exposure: Float = 0f,       // -2.0 .. +2.0 EV
    val contrast: Float = 0f,       // -1.0 .. +1.0
    val temperature: Float = 0f,    // -1.0 (cool) .. +1.0 (warm)
    val tint: Float = 0f,           // -1.0 (green) .. +1.0 (magenta)
    val saturation: Float = 0f,     // -1.0 .. +1.0
    val shadows: Float = 0f,        // -1.0 .. +1.0
    val highlights: Float = 0f,     // -1.0 .. +1.0
    val liftR: Float = 0f,
    val liftG: Float = 0f,
    val liftB: Float = 0f,
    val gainR: Float = 1f,
    val gainG: Float = 1f,
    val gainB: Float = 1f,
    val gamma: Float = 1f,
    val shadowTintR: Float = 0f,
    val shadowTintG: Float = 0f,
    val shadowTintB: Float = 0f,
    val highlightTintR: Float = 0f,
    val highlightTintG: Float = 0f,
    val highlightTintB: Float = 0f,
    val monochrome: Boolean = false,
    val logToRec709: Boolean = false,
    val fadedBlack: Float = 0f,     // 0 .. 0.14 for vintage matte film lift
    val tealOrangeShift: Float = 0f // 0 .. 1.0 split push
) {
    val isNeutral: Boolean
        get() = exposure == 0f && contrast == 0f && temperature == 0f && tint == 0f &&
            saturation == 0f && shadows == 0f && highlights == 0f &&
            !monochrome && !logToRec709 && fadedBlack == 0f && tealOrangeShift == 0f
}

@Immutable
data class LutItem(
    val id: String,
    val name: String,
    val description: String,
    val category: LutCategory,
    val tags: List<String>,
    val author: String,
    val license: String,
    val gridSize: Int,
    val fileSizeBytes: Long,
    val format: LutFormat,
    val inputProfile: InputProfile,
    val recommendedIntensity: Int,
    val addedAtMillis: Long,
    val version: Int,
    val sha256: String,
    val previewSample: SampleScene,
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isImported: Boolean = false,
    val isCloud: Boolean = false,
    val popularityScore: Int = 0,
    val lastViewedAtMillis: Long = 0L,
    val downloadStatus: DownloadStatus = DownloadStatus.IDLE,
    val downloadProgress: Int = 0,
    val downloadedUri: String? = null,
    val customCubePath: String? = null,
    val customPreviewUri: String? = null,
    val cloudDownloadUrl: String? = null,
    val recipe: LutRecipe? = null
)

@Immutable
data class LutFolder(
    val id: String,
    val name: String,
    val createdAtMillis: Long,
    val lutIds: List<String> = emptyList()
)
