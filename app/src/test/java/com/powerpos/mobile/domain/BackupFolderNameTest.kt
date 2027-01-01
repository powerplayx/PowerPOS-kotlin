package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupFolderNameTest {
    @Test
    fun keepsReadableCategoryNamesIncludingThaiUnderscoresAndAmpersands() {
        assertEquals("Noodles", BackupFolderName.forCategory("Noodles"))
        assertEquals("Fast_Food", BackupFolderName.forCategory("Fast_Food"))
        assertEquals("Rice & Curry", BackupFolderName.forCategory("Rice & Curry"))
        assertEquals("เครื่องดื่ม", BackupFolderName.forCategory("เครื่องดื่ม"))
    }

    @Test
    fun replacesUnsafeCharactersCollapsesWhitespaceAndTrimsHiddenOrTrailingDots() {
        assertEquals("Rice Curry", BackupFolderName.forCategory("  Rice / Curry:  "))
        assertEquals("A B C", BackupFolderName.forCategory("A\\B? C*"))
        assertEquals("snacks", BackupFolderName.forCategory("..snacks..."))
        assertEquals("Drinks", BackupFolderName.forCategory(".  Drinks  ."))
        assertEquals("Food Drink", BackupFolderName.forCategory("Food\tDrink"))
    }

    @Test
    fun fallsBackForBlankOrUnsafeNamesAndAvoidsTheRootBackupFiles() {
        assertEquals("Uncategorised", BackupFolderName.forCategory(""))
        assertEquals("Uncategorised", BackupFolderName.forCategory("   "))
        assertEquals("Uncategorised", BackupFolderName.forCategory(" ... "))
        assertEquals("Uncategorised", BackupFolderName.forCategory("///"))
        assertEquals("Uncategorised", BackupFolderName.forCategory("\u0000\u0007"))
        assertEquals("shoplogo.png-category", BackupFolderName.forCategory("shoplogo.png"))
        assertEquals("shopsetting.json-category", BackupFolderName.forCategory("shopsetting.json"))
        assertEquals("SHOPLOGO.PNG-category", BackupFolderName.forCategory("SHOPLOGO.PNG"))
    }
}
