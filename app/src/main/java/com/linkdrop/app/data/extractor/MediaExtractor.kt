package com.linkdrop.app.data.extractor

import com.linkdrop.app.domain.model.ExtractionResult

interface MediaExtractor {
    suspend fun extract(parsedLink: ParsedLink): ExtractionResult
}
