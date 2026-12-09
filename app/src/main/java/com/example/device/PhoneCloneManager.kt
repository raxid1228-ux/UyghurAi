package com.example.device

import android.content.Context
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ContactsExportResult(
    val file: File,
    val count: Int,
    val sha256: String
)

/**
 * Handles Phone Clone data packaging (Contacts -> standard vCard 3.0) with strict local privacy.
 */
object PhoneCloneManager {

    suspend fun exportContactsToVcf(context: Context, outputDir: File): Result<ContactsExportResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                outputDir.mkdirs()
                val vcfFile = File(outputDir, "uchqur_contacts_${System.currentTimeMillis()}.vcf")
                val vcfBuilder = StringBuilder()
                var count = 0

                val cursor = context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                )
                cursor?.use { c ->
                    val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (c.moveToNext()) {
                        val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty().trim() else ""
                        val phone = if (numIdx >= 0) c.getString(numIdx).orEmpty().trim() else ""
                        if (name.isNotEmpty() || phone.isNotEmpty()) {
                            vcfBuilder.appendLine("BEGIN:VCARD")
                            vcfBuilder.appendLine("VERSION:3.0")
                            vcfBuilder.appendLine("FN:$name")
                            if (phone.isNotEmpty()) vcfBuilder.appendLine("TEL;TYPE=CELL:$phone")
                            vcfBuilder.appendLine("END:VCARD")
                            count++
                        }
                    }
                }
                vcfFile.writeText(vcfBuilder.toString(), Charsets.UTF_8)
                val sha = ChecksumUtil.sha256(vcfFile)
                ContactsExportResult(vcfFile, count, sha)
            }
        }
}
