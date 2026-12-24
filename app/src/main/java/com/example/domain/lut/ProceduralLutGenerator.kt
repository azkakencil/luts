package com.example.domain.lut

import com.example.domain.model.InputProfile
import com.example.domain.model.LutCategory
import com.example.domain.model.LutFormat
import com.example.domain.model.LutItem
import com.example.domain.model.LutRecipe
import com.example.domain.model.SampleScene
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

/**
 * Generates original procedural 3D LUTs via lift/gamma/gain, S-curve contrast,
 * saturation, split toning, temperature/tint, and Log-to-Rec.709 transforms.
 * No third-party trademarks or film stock names are used.
 */
object ProceduralLutGenerator {

    fun generateFromRecipe(
        recipe: LutRecipe,
        size: Int = 17,
        title: String = "Custom LutStudio"
    ): CubeLut {
        val data = FloatArray(size * size * size * 3)
        val denom = (size - 1).toFloat()
        var p = 0
        for (bi in 0 until size) {
            val b0 = bi / denom
            for (gi in 0 until size) {
                val g0 = gi / denom
                for (ri in 0 until size) {
                    val r0 = ri / denom
                    var r = r0
                    var g = g0
                    var b = b0

                    // 1. Optional Log -> Rec.709 tone expansion
                    if (recipe.logToRec709) {
                        r = applyLogToRec709(r)
                        g = applyLogToRec709(g)
                        b = applyLogToRec709(b)
                    }

                    // 2. Exposure in EV stops
                    if (recipe.exposure != 0f) {
                        val expGain = 2f.pow(recipe.exposure)
                        r *= expGain
                        g *= expGain
                        b *= expGain
                    }

                    // 3. Temperature & Tint white balance shift
                    if (recipe.temperature != 0f) {
                        r *= 1f + recipe.temperature * 0.18f
                        b *= 1f - recipe.temperature * 0.18f
                    }
                    if (recipe.tint != 0f) {
                        g *= 1f - recipe.tint * 0.14f
                        r *= 1f + recipe.tint * 0.05f
                        b *= 1f + recipe.tint * 0.05f
                    }

                    // 4. Lift / Gamma / Gain per channel
                    r = (r * recipe.gainR + recipe.liftR).coerceIn(0f, 1.5f)
                    g = (g * recipe.gainG + recipe.liftG).coerceIn(0f, 1.5f)
                    b = (b * recipe.gainB + recipe.liftB).coerceIn(0f, 1.5f)
                    if (recipe.gamma != 1f) {
                        val inv = 1f / recipe.gamma.coerceIn(0.35f, 2.8f)
                        r = r.coerceIn(0f, 1f).pow(inv)
                        g = g.coerceIn(0f, 1f).pow(inv)
                        b = b.coerceIn(0f, 1f).pow(inv)
                    }

                    // 5. Shadows & Highlights localized tone shaping
                    val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
                    val shadowMask = (1f - luma).pow(2f)
                    val highlightMask = luma.pow(2f)
                    if (recipe.shadows != 0f) {
                        val sShift = recipe.shadows * 0.22f * shadowMask
                        r += sShift; g += sShift; b += sShift
                    }
                    if (recipe.highlights != 0f) {
                        val hShift = recipe.highlights * 0.22f * highlightMask
                        r += hShift; g += hShift; b += hShift
                    }

                    // 6. Split toning (shadows / highlights color balance)
                    r += recipe.shadowTintR * shadowMask + recipe.highlightTintR * highlightMask
                    g += recipe.shadowTintG * shadowMask + recipe.highlightTintG * highlightMask
                    b += recipe.shadowTintB * shadowMask + recipe.highlightTintB * highlightMask

                    // 7. Teal & Orange skin/shadow separation
                    if (recipe.tealOrangeShift > 0f) {
                        val t = recipe.tealOrangeShift
                        val midWarm = exp(-((luma - 0.60f) * (luma - 0.60f)) / 0.14f)
                        r += 0.11f * t * midWarm - 0.09f * t * shadowMask
                        g += 0.02f * t * shadowMask
                        b += 0.12f * t * shadowMask - 0.09f * t * midWarm
                    }

                    // 8. S-Curve Contrast
                    if (recipe.contrast != 0f) {
                        val k = 1f + recipe.contrast * 0.95f
                        r = applySCurve(r.coerceIn(0f, 1f), k)
                        g = applySCurve(g.coerceIn(0f, 1f), k)
                        b = applySCurve(b.coerceIn(0f, 1f), k)
                    }

                    // 9. Saturation / Monochrome
                    val lumAfter = (0.2126f * r + 0.7152f * g + 0.0722f * b)
                    if (recipe.monochrome) {
                        val mono = (0.26f * r + 0.60f * g + 0.14f * b).coerceIn(0f, 1f)
                        r = mono + recipe.highlightTintR * highlightMask + recipe.shadowTintR * shadowMask
                        g = mono + recipe.highlightTintG * highlightMask + recipe.shadowTintG * shadowMask
                        b = mono + recipe.highlightTintB * highlightMask + recipe.shadowTintB * shadowMask
                    } else if (recipe.saturation != 0f) {
                        val sat = (1f + recipe.saturation).coerceIn(0f, 2.2f)
                        r = lumAfter + (r - lumAfter) * sat
                        g = lumAfter + (g - lumAfter) * sat
                        b = lumAfter + (b - lumAfter) * sat
                    }

                    // 10. Optional matte faded black lift
                    if (recipe.fadedBlack > 0f) {
                        val fb = recipe.fadedBlack.coerceIn(0f, 0.16f)
                        r = fb + r * (1f - fb * 0.85f)
                        g = fb + g * (1f - fb * 0.85f)
                        b = fb + b * (1f - fb * 0.85f)
                    }

                    data[p++] = r.coerceIn(0f, 1f)
                    data[p++] = g.coerceIn(0f, 1f)
                    data[p++] = b.coerceIn(0f, 1f)
                }
            }
        }
        return CubeLut(size, data, title)
    }

    private fun applySCurve(x: Float, k: Float): Float {
        if (abs(k - 1f) < 0.001f) return x
        return if (k > 1f) {
            val s = x * x * (3f - 2f * x)
            val mix = (k - 1f).coerceIn(0f, 1.2f) * 0.72f
            x + (s - x) * mix
        } else {
            val flatten = (1f - k).coerceIn(0f, 0.9f) * 0.65f
            x + (0.5f - x) * flatten
        }
    }

    private fun applyLogToRec709(v: Float): Float {
        // Clean balanced flat-log expansion curve approximating camera S-curve restoration
        val x = v.coerceIn(0f, 1f)
        val lin = ((10f.pow(x * 1.45f) - 1f) / (10f.pow(1.45f) - 1f)).coerceIn(0f, 1f)
        val pivoted = max(0f, lin).pow(0.86f)
        val s = pivoted * pivoted * (3f - 2f * pivoted)
        return (pivoted * 0.45f + s * 0.55f).coerceIn(0f, 1f)
    }

    /**
     * 28 original procedural LUT definitions spanning all 14 LutStudio categories.
     */
    fun builtInCatalog(): List<LutItem> {
        val baseTime = 1765000000000L
        val entries = listOf(
            // 1. Cinematic
            def("senja_horizon", "Senja Horizon", "Kontras lembut dengan bayangan sejuk kebiruan dan sorotan emas halus.",
                LutCategory.CINEMATIC, listOf("sinematik", "hangat", "film", "sore"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 82, 98,
                LutRecipe(contrast = 0.28f, temperature = 0.14f, saturation = -0.06f, shadows = -0.10f, shadowTintB = 0.05f, highlightTintR = 0.06f, highlightTintG = 0.02f)),
            def("kaca_atelier", "Kaca Atelier", "Tampilan layar lebar bersih dengan midtone seimbang dan highlight krem.",
                LutCategory.CINEMATIC, listOf("atelier", "bersih", "krem", "narasi"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 78, 91,
                LutRecipe(contrast = 0.22f, temperature = 0.06f, saturation = -0.12f, shadows = 0.06f, fadedBlack = 0.025f, highlightTintR = 0.04f, highlightTintG = 0.03f)),

            // 2. Teal & Orange
            def("pesisir_teal", "Pesisir Teal", "Pemisahan bayangan teal dalam dan kulit/cahaya jingga alami untuk vlog.",
                LutCategory.TEAL_ORANGE, listOf("teal", "orange", "pantai", "vlog"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 75, 99,
                LutRecipe(contrast = 0.25f, saturation = 0.08f, tealOrangeShift = 0.85f, shadows = -0.06f)),
            def("neon_terakota", "Neon Terakota", "Varian teal-oranye berenergi tinggi dengan shadow cyan bersih.",
                LutCategory.TEAL_ORANGE, listOf("teal", "jingga", "dinamis", "aksi"), SampleScene.NIGHT,
                InputProfile.STANDARD, 70, 94,
                LutRecipe(contrast = 0.34f, saturation = 0.12f, tealOrangeShift = 1.0f, highlights = -0.08f)),

            // 3. Film Vintage
            def("arsip_hangat", "Arsip Hangat", "Hitam terangkat halus dengan nuansa nostalgia amber dan hijau lembut.",
                LutCategory.FILM_VINTAGE, listOf("vintage", "matte", "nostalgia", "hangat"), SampleScene.FOOD,
                InputProfile.STANDARD, 80, 92,
                LutRecipe(contrast = 0.10f, temperature = 0.22f, saturation = -0.18f, fadedBlack = 0.075f, shadowTintG = 0.03f, highlightTintR = 0.07f)),
            def("kertas_sephia", "Kertas Sephia", "Tampilan analog pudar yang tenang dengan highlight kekuningan klasik.",
                LutCategory.FILM_VINTAGE, listOf("analog", "pudar", "retro", "klasik"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 72, 86,
                LutRecipe(contrast = -0.04f, temperature = 0.26f, tint = 0.08f, saturation = -0.26f, fadedBlack = 0.09f, shadowTintB = -0.02f)),

            // 4. Moody
            def("hujan_tenang", "Hujan Tenang", "Bayangan dalam, saturasi diredam, cocok untuk cerita tenang dan dramatis.",
                LutCategory.MOODY, listOf("moody", "gelap", "hujan", "dramatis"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 84, 93,
                LutRecipe(exposure = -0.18f, contrast = 0.32f, temperature = -0.14f, saturation = -0.28f, shadows = -0.18f, shadowTintB = 0.05f, shadowTintG = 0.03f)),
            def("kabut_pinus", "Kabut Pinus", "Nuansa hutan sejuk bernada slate-hijau dengan highlight lembut.",
                LutCategory.MOODY, listOf("kabut", "hutan", "dingin", "matte"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 78, 88,
                LutRecipe(exposure = -0.12f, contrast = 0.20f, temperature = -0.18f, tint = -0.12f, saturation = -0.22f, fadedBlack = 0.05f)),

            // 5. Pastel
            def("embun_pastel", "Embun Pastel", "Terang, lapang, dan manis dengan bayangan merah muda-biru super lembut.",
                LutCategory.PASTEL, listOf("pastel", "cerah", "lembut", "estetik"), SampleScene.FOOD,
                InputProfile.STANDARD, 75, 90,
                LutRecipe(exposure = 0.22f, contrast = -0.16f, saturation = -0.10f, shadows = 0.20f, fadedBlack = 0.05f, shadowTintR = 0.04f, highlightTintB = 0.04f)),
            def("awan_pagi", "Awan Pagi", "Kontras rendah dengan langit biru pucat dan kulit cerah natural.",
                LutCategory.PASTEL, listOf("pagi", "airy", "cerah", "kafe"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 70, 82,
                LutRecipe(exposure = 0.16f, contrast = -0.12f, temperature = -0.05f, saturation = -0.14f, highlights = 0.06f, fadedBlack = 0.04f)),

            // 6. Travel
            def("pulau_cerah", "Pulau Cerah", "Hijau tropis segar, langit biru bersih, dan kontras tajam siap media sosial.",
                LutCategory.TRAVEL, listOf("travel", "tropis", "liburan", "segar"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 80, 95,
                LutRecipe(exposure = 0.08f, contrast = 0.24f, temperature = 0.08f, saturation = 0.18f, highlights = -0.06f, shadows = 0.10f)),
            def("jejak_samudra", "Jejak Samudra", "Cerah dan tajam untuk pemandangan laut, bukit, dan jalan raya pagi.",
                LutCategory.TRAVEL, listOf("laut", "jalan", "petualangan", "cerah"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 76, 85,
                LutRecipe(contrast = 0.20f, temperature = -0.08f, saturation = 0.14f, tealOrangeShift = 0.35f)),

            // 7. Portrait & Skin Tone
            def("kulit_alami", "Kulit Alami", "Menjaga kehangatan warna kulit sehat tanpa membuat putih berubah kuning.",
                LutCategory.PORTRAIT, listOf("potret", "kulit", "natural", "beauty"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 74, 96,
                LutRecipe(exposure = 0.10f, contrast = 0.08f, temperature = 0.08f, tint = 0.06f, saturation = -0.04f, shadows = 0.14f, highlightTintR = 0.03f)),
            def("studio_sutera", "Studio Sutera", "Transisi highlight lembut dan tone peachy tipis untuk potret editorial.",
                LutCategory.PORTRAIT, listOf("editorial", "halus", "peach", "studio"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 68, 87,
                LutRecipe(exposure = 0.12f, contrast = 0.04f, temperature = 0.11f, tint = 0.08f, saturation = -0.10f, fadedBlack = 0.02f, highlightTintR = 0.04f)),

            // 8. Food
            def("sajian_hangat", "Sajian Hangat", "Menonjolkan warna kopi, roti, dan rempah agar tampak menggugah selera.",
                LutCategory.FOOD, listOf("makanan", "kafe", "kopi", "hangat"), SampleScene.FOOD,
                InputProfile.STANDARD, 80, 92,
                LutRecipe(exposure = 0.08f, contrast = 0.22f, temperature = 0.18f, saturation = 0.20f, shadows = 0.08f)),
            def("brunch_segar", "Brunch Segar", "Putih meja tetap bersih sementara sayur hijau dan kuning telur berkilau.",
                LutCategory.FOOD, listOf("kuliner", "bersih", "segar", "bright"), SampleScene.FOOD,
                InputProfile.STANDARD, 76, 84,
                LutRecipe(exposure = 0.16f, contrast = 0.14f, temperature = 0.04f, tint = -0.04f, saturation = 0.16f, highlights = 0.04f)),

            // 9. Night & Neon
            def("gang_prisma", "Gang Prisma", "Sorotan cyan dan magenta neon menyala bersih di atas aspal basah malam.",
                LutCategory.NIGHT_NEON, listOf("malam", "neon", "cyan", "kota"), SampleScene.NIGHT,
                InputProfile.STANDARD, 82, 97,
                LutRecipe(contrast = 0.36f, temperature = -0.16f, tint = 0.18f, saturation = 0.24f, shadows = -0.12f, shadowTintB = 0.09f, highlightTintR = 0.05f)),
            def("lampu_kota", "Lampu Kota", "Mengendalikan highlight lampu jalan agar tetap hangat tanpa overexpose.",
                LutCategory.NIGHT_NEON, listOf("malam", "lampu", "street", "hangat"), SampleScene.NIGHT,
                InputProfile.STANDARD, 78, 89,
                LutRecipe(contrast = 0.26f, temperature = 0.08f, saturation = 0.10f, highlights = -0.22f, shadowTintB = 0.06f)),

            // 10. Black & White
            def("monokrom_perak", "Monokrom Perak", "Hitam putih tajam bergaya perak gelap dengan rentang nada tengah kaya.",
                LutCategory.BLACK_WHITE, listOf("hitam putih", "bw", "monokrom", "klasik"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 100, 91,
                LutRecipe(contrast = 0.42f, shadows = -0.08f, highlights = 0.06f, monochrome = true)),
            def("grafit_matte", "Grafit Matte", "Monokrom lembut dengan shadow terangkat halus untuk dokumenter.",
                LutCategory.BLACK_WHITE, listOf("dokumenter", "matte", "bw", "tenang"), SampleScene.NIGHT,
                InputProfile.STANDARD, 92, 83,
                LutRecipe(contrast = 0.18f, fadedBlack = 0.07f, monochrome = true, shadowTintB = 0.02f)),

            // 11. Wedding
            def("ikrar_mutiara", "Ikrar Mutiara", "Gaun putih bersih berkilau mutiara dengan kehangatan alami pada kulit.",
                LutCategory.WEDDING, listOf("wedding", "putih", "romantis", "bersih"), SampleScene.PORTRAIT,
                InputProfile.STANDARD, 72, 93,
                LutRecipe(exposure = 0.18f, contrast = 0.04f, temperature = 0.07f, saturation = -0.10f, shadows = 0.18f, highlightTintR = 0.02f, highlightTintB = 0.02f)),
            def("taman_satin", "Taman Satin", "Warna daun lembut dan rona hangat romantis untuk resepsi luar ruang.",
                LutCategory.WEDDING, listOf("resepsi", "outdoor", "lembut", "hijau"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 70, 86,
                LutRecipe(exposure = 0.12f, contrast = 0.06f, temperature = 0.10f, saturation = -0.16f, fadedBlack = 0.03f, highlightTintR = 0.04f)),

            // 12. Nature
            def("zamrud_embun", "Zamrud Embun", "Menajamkan hijau tropis dan tekstur bukit tanpa tampak berlebihan.",
                LutCategory.NATURE, listOf("alam", "hijau", "bukit", "zamrud"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 78, 90,
                LutRecipe(contrast = 0.22f, tint = -0.10f, saturation = 0.16f, shadows = 0.06f, shadowTintG = 0.03f)),
            def("lembah_surya", "Lembah Surya", "Sinar pagi keemasan menyinari dedaunan dengan kontras halus.",
                LutCategory.NATURE, listOf("surya", "emas", "daun", "pagi"), SampleScene.LANDSCAPE,
                InputProfile.STANDARD, 76, 85,
                LutRecipe(exposure = 0.08f, contrast = 0.16f, temperature = 0.20f, saturation = 0.10f, highlightTintR = 0.05f, highlightTintG = 0.03f)),

            // 13. Urban
            def("beton_dingin", "Beton Dingin", "Arsitektur abu-biru tajam dengan aksen warna merah dan kuning tetap hidup.",
                LutCategory.URBAN, listOf("urban", "kota", "beton", "minimalis"), SampleScene.NIGHT,
                InputProfile.STANDARD, 80, 89,
                LutRecipe(contrast = 0.30f, temperature = -0.18f, saturation = -0.18f, shadows = -0.06f, shadowTintB = 0.04f)),
            def("aspal_sore", "Aspal Sore", "Nuansa street photography modern dengan kontras tegas dan bayangan neutral.",
                LutCategory.URBAN, listOf("street", "aspal", "modern", "kontras"), SampleScene.NIGHT,
                InputProfile.STANDARD, 76, 84,
                LutRecipe(contrast = 0.28f, temperature = 0.06f, saturation = -0.10f, highlights = -0.10f)),

            // 14. Log to Rec.709
            def("log_bersih_709", "Log Bersih 709", "Konversi profil Log datar ke kontras Rec.709 netral untuk koreksi lanjutan.",
                LutCategory.LOG_TO_REC709, listOf("log", "rec709", "konversi", "netral"), SampleScene.LANDSCAPE,
                InputProfile.LOG, 100, 96,
                LutRecipe(contrast = 0.18f, saturation = 0.12f, logToRec709 = true)),
            def("log_sinema_709", "Log Sinema 709", "Konversi Log ke Rec.709 siap pakai dengan roll-off highlight sinematik.",
                LutCategory.LOG_TO_REC709, listOf("log", "rec709", "sinema", "rolloff"), SampleScene.PORTRAIT,
                InputProfile.LOG, 95, 92,
                LutRecipe(contrast = 0.26f, temperature = 0.06f, saturation = 0.08f, highlights = -0.12f, logToRec709 = true, tealOrangeShift = 0.28f))
        )
        return entries.mapIndexed { idx, item ->
            item.copy(addedAtMillis = baseTime + idx * 86_400_000L)
        }
    }

    private fun def(
        id: String,
        name: String,
        description: String,
        category: LutCategory,
        tags: List<String>,
        sample: SampleScene,
        profile: InputProfile,
        recIntensity: Int,
        popularity: Int,
        recipe: LutRecipe
    ): LutItem {
        // Approximate 17^3 Adobe .cube byte size (~135 KB)
        val estimatedBytes = 138_420L
        return LutItem(
            id = id,
            name = name,
            description = description,
            category = category,
            tags = tags,
            author = "LutStudio Lab",
            license = "CC0 / Bebas Distribusi",
            gridSize = 17,
            fileSizeBytes = estimatedBytes,
            format = LutFormat.CUBE,
            inputProfile = profile,
            recommendedIntensity = recIntensity,
            addedAtMillis = 0L,
            version = 1,
            sha256 = "builtin-$id-v1",
            previewSample = sample,
            isBuiltIn = true,
            popularityScore = popularity,
            recipe = recipe
        )
    }
}
