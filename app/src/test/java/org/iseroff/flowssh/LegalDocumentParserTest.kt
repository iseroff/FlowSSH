package org.iseroff.flowssh.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalDocumentParserTest {

    @Test
    fun parseMarkdown_stripsSyntaxAndExtractsBlocks() {
        val sample = """
            # Third-Party Licenses

            FlowSSH uses [`mwiede/jsch`](https://github.com/mwiede/jsch) and **Apache 2.0**:

            ---

            ## 1. JSch (`com.github.mwiede:jsch`)

            ### 1.1. License

            - First item
            - Second item

            ```text
            Copyright (c) 2002-2015 Example Author.
            All rights reserved.

            Redistribution and use in source and binary forms,
            with or without modification, are permitted.
            ```
        """.trimIndent()

        val blocks = LegalDocumentParser.parseMarkdown(sample)

        assertTrue(blocks[0] is LegalDocBlock.Heading1)
        assertTrue(blocks.any { it is LegalDocBlock.Divider })
        assertTrue(blocks.any { it is LegalDocBlock.Heading2 })
        assertTrue(blocks.any { it is LegalDocBlock.Heading3 })
        assertEquals(2, blocks.count { it is LegalDocBlock.BulletItem })

        val paragraph = blocks.filterIsInstance<LegalDocBlock.Paragraph>().first()
        val link = paragraph.spans.filterIsInstance<DocInlineSpan.Link>().first()
        assertEquals("mwiede/jsch", link.label)
        assertEquals("https://github.com/mwiede/jsch", link.url)

        val bold = paragraph.spans.filterIsInstance<DocInlineSpan.Bold>().first()
        assertEquals("Apache 2.0", bold.text)

        val card = blocks.filterIsInstance<LegalDocBlock.LicenseCard>().single()
        assertFalse(card.text.contains("```"))
        assertTrue(card.text.contains("Redistribution and use in source and binary forms, with or without modification, are permitted."))
    }

    @Test
    fun parseGplLicense_reflowsParagraphsAndExtractsSections() {
        val sample = """
                                GNU GENERAL PUBLIC LICENSE
                                   Version 3, 29 June 2007

              The GNU General Public License is a free, copyleft license for
            software and other kinds of works.

              0. Definitions.

              "This License" refers to version 3 of the GNU General Public License.
            Each licensee is addressed as "you".
        """.trimIndent()

        val blocks = LegalDocumentParser.parseGplLicense(sample)

        assertTrue(blocks[0] is LegalDocBlock.Heading1)
        assertTrue(blocks[1] is LegalDocBlock.Heading2)

        val preambleParagraph = blocks[2] as LegalDocBlock.Paragraph
        assertEquals(
            "The GNU General Public License is a free, copyleft license for software and other kinds of works.",
            (preambleParagraph.spans.single() as DocInlineSpan.Plain).text
        )

        val sectionHeader = blocks[3] as LegalDocBlock.Heading2
        assertEquals("0. Definitions.", (sectionHeader.spans.single() as DocInlineSpan.Plain).text)

        val sectionBody = blocks[4] as LegalDocBlock.Paragraph
        assertEquals(
            "\"This License\" refers to version 3 of the GNU General Public License. Each licensee is addressed as \"you\".",
            (sectionBody.spans.single() as DocInlineSpan.Plain).text
        )
    }
}
