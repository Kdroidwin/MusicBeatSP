package com.music.bitchord.data.xml

import org.w3c.dom.Document
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** Parses untrusted XML without relying on JAXP features Android does not implement. */
internal object SafeXmlParser {
    private val doctypeDeclaration = Regex("<!\\s*DOCTYPE\\b", RegexOption.IGNORE_CASE)

    fun parse(xml: String, namespaceAware: Boolean): Document? {
        if (xml.isBlank() || doctypeDeclaration.containsMatchIn(xml)) return null
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = namespaceAware
                setExpandEntityReferences(false)
                // Android's factory throws for this setter even when set to false.
                runCatching { isXIncludeAware = false }
                listOf(
                    "http://apache.org/xml/features/disallow-doctype-decl" to true,
                    "http://xml.org/sax/features/external-general-entities" to false,
                    "http://xml.org/sax/features/external-parameter-entities" to false,
                    "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
                    XMLConstants.FEATURE_SECURE_PROCESSING to true,
                ).forEach { (feature, enabled) -> runCatching { setFeature(feature, enabled) } }
                runCatching {
                    setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "")
                }
                runCatching {
                    setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "")
                }
            }
            factory.newDocumentBuilder().apply {
                // Defense in depth for implementations with different defaults.
                setEntityResolver { _, _ -> InputSource(StringReader("")) }
            }.parse(InputSource(StringReader(xml)))
        }.getOrNull()
    }
}
