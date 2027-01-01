package com.powerpos.mobile.domain

import java.security.MessageDigest
import java.util.Locale

/**
 * Parsed filename for the folder importer. It follows PowerPOS-online's
 * `barcode_description_qty_[unit_]price1_price2_price3.jpg` convention, with
 * the same two repairs for real supplier exports: a missing barcode receives
 * a stable `CNN-AUTO-…` barcode, and extra underscores before the last three
 * fields are joined into the unit with spaces.
 */
data class FolderImportParsed(
    val ok: Boolean = false,
    val error: String? = null,
    val barcode: String = "",
    val description: String = "",
    val qty: Double = 0.0,
    val unit: String = "",
    val price1: Double = 0.0,
    val price2: Double = 0.0,
    val price3: Double = 0.0,
    val autoBarcode: Boolean = false,
    val repaired: Boolean = false,
)

/** One JPG found inside a category subfolder selected from a document tree. */
data class FolderImportFile(
    val name: String,
    val documentId: String,
    val parsed: FolderImportParsed,
)

/** An immediate subfolder of the chosen source folder. */
data class FolderImportFolder(
    val name: String,
    val slug: String,
    val files: List<FolderImportFile>,
) {
    val total: Int get() = files.size
    val ready: Int get() = files.count { it.parsed.ok }
    val autoBarcodes: Int get() = files.count { it.parsed.ok && it.parsed.autoBarcode }
    val repaired: Int get() = files.count { it.parsed.ok && it.parsed.repaired }
    val errors: Int get() = total - ready
}

/** The result of scanning one chosen folder tree. */
data class FolderImportScan(
    val treeUri: String,
    val treeName: String,
    val folders: List<FolderImportFolder>,
) {
    val totalImages: Int get() = folders.sumOf { it.total }
    val readyImages: Int get() = folders.sumOf { it.ready }
}

/** Raw document entries supplied by the storage layer before filename parsing. */
data class FolderImportSourceFile(val documentId: String, val name: String)
data class FolderImportFolderSource(val name: String, val files: List<FolderImportSourceFile>)

/** Per-folder result of an import run. */
data class FolderImportFolderReport(
    val folder: String,
    val categoryId: Long,
    val categoryName: String,
    val categoryCreated: Boolean,
    val total: Int,
    val imported: Int,
    val updated: Int,
    val errors: Int,
    val autoBarcodes: Int,
    val errorDetails: List<String>,
)

/** Summary shown after a folder import. */
data class FolderImportReport(
    val folders: List<FolderImportFolderReport>,
    val imported: Int,
    val updated: Int,
    val errors: Int,
    val categoriesCreated: Int,
    val autoBarcodes: Int,
    val globalErrors: List<String> = emptyList(),
)

object FolderImportParser {
    private val EXTENSION = Regex("^(.+)\\.(jpe?g)$", RegexOption.IGNORE_CASE)
    private val BARCODE = Regex("^[A-Za-z0-9][A-Za-z0-9.\\-]{0,63}$")
    private val WHITESPACE = Regex("\\s+")

    fun parse(filename: String, sourceKey: String = ""): FolderImportParsed {
        val normal = ImageParser.parse(filename)
        if (normal.ok) {
            return FolderImportParsed(
                ok = true,
                barcode = normal.barcode,
                description = normal.description,
                qty = normal.qty,
                unit = normal.unit,
                price1 = normal.price1,
                price2 = normal.price2,
                price3 = normal.price3,
            )
        }
        return repair(filename, sourceKey, normal.error)
    }

    private fun repair(filename: String, sourceKey: String, originalError: String): FolderImportParsed {
        val cleanName = filename.trim().replace('\\', '/').substringAfterLast('/')
        if (cleanName.isEmpty() || cleanName.startsWith(".")) {
            return invalid("The filename is empty or starts with a dot.")
        }
        val extension = EXTENSION.matchEntire(cleanName)
            ?: return invalid("Only .jpg or .jpeg files are accepted.")
        val base = extension.groupValues[1].trim()
        val parts = base.split("_")
        if (parts.size < 6) return invalid(originalError)

        val priceParts = parts.takeLast(3)
        val head = parts.dropLast(3)
        if (head.size < 3) return invalid(originalError)

        var barcode = head[0].trim()
        val description = WHITESPACE.replace(head[1], " ").trim()
        val qtyRaw = head[2].trim()
        val unit = WHITESPACE.replace(head.drop(3).joinToString(" "), " ").trim()
        var autoBarcode = false

        if (barcode.isEmpty()) {
            barcode = autoBarcode(sourceKey, cleanName)
            autoBarcode = true
        } else if (!BARCODE.matches(barcode)) {
            return invalid("The barcode must be 1-64 characters using letters, numbers, dots or dashes.")
        }
        if (description.isEmpty()) return invalid("Description is required.")
        if (description.length > 190) return invalid("Description must be 190 characters or fewer.")
        if (description.contains('_')) {
            return invalid("The description still contains an underscore. Rename the file and scan again.")
        }
        if (unit.length > 32) return invalid("The unit part must be 32 characters or fewer.")

        val qty = parseNumber(qtyRaw)
        if (qty == null || qty < -99999999.0 || qty > 99999999.0) {
            return invalid("Quantity must be a number between -99,999,999 and 99,999,999.")
        }
        val prices = priceParts.mapIndexed { index, raw ->
            val price = parseNumber(raw)
            if (price == null || price < 0.0 || price > 99999999.99) {
                return invalid("${PriceTier.label(index + 1)} must be a non-negative number.")
            }
            Money.round2(price)
        }

        return FolderImportParsed(
            ok = true,
            barcode = barcode,
            description = description,
            qty = Money.round3(qty),
            unit = unit,
            price1 = prices[0],
            price2 = prices[1],
            price3 = prices[2],
            autoBarcode = autoBarcode,
            repaired = true,
        )
    }

    private fun invalid(message: String) = FolderImportParsed(ok = false, error = message)

    private fun parseNumber(raw: String): Double? =
        raw.trim().replace(",", "").replace(" ", "").toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Mirrors PowerPOS-online's SHA-1 based stable auto barcode. */
    fun autoBarcode(sourceKey: String, filename: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$sourceKey|$filename".toByteArray(Charsets.UTF_8))
        val short = buildString {
            for (index in 0 until 5) append("%02x".format(digest[index].toInt() and 0xFF))
        }
        return "CNN-AUTO-$short"
    }
}

object FolderImportScanner {
    fun isJpeg(filename: String): Boolean =
        filename.endsWith(".jpg", ignoreCase = true) || filename.endsWith(".jpeg", ignoreCase = true)

    /**
     * Groups raw storage entries into immediate category folders. Root-level
     * files and subfolders without JPGs are ignored, matching PowerPOS-online.
     */
    fun scan(
        treeUri: String,
        treeName: String,
        sources: List<FolderImportFolderSource>,
    ): FolderImportScan {
        val folders = sources.asSequence()
            .filter { it.name.isNotBlank() && !it.name.startsWith(".") }
            .map { source ->
                val files = source.files.asSequence()
                    .filter { it.name.isNotBlank() && !it.name.startsWith(".") && isJpeg(it.name) }
                    .map { file ->
                        FolderImportFile(
                            name = file.name,
                            documentId = file.documentId,
                            parsed = FolderImportParser.parse(file.name, "${source.name}/${file.name}"),
                        )
                    }
                    .sortedWith(compareBy<FolderImportFile> { it.name.lowercase(Locale.ROOT) }.thenBy { it.name })
                    .toList()
                FolderImportFolder(name = source.name, slug = ImageParser.slugify(source.name), files = files)
            }
            .filter { it.files.isNotEmpty() }
            .sortedWith(compareBy<FolderImportFolder> { it.name.lowercase(Locale.ROOT) }.thenBy { it.name })
            .toList()
        return FolderImportScan(treeUri = treeUri, treeName = treeName, folders = folders)
    }
}
