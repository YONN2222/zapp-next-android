package com.yonn2222.zapp.data.catalog

import org.joda.time.DateTime

/** @param publishedAt null for series and if the broadcaster does not tell it */
data class SearchResult(val item: CatalogItem, val publishedAt: DateTime? = null)

/** Part of the search results of one broadcaster, the best ones first. */
data class SearchPage(val results: List<SearchResult>, val nextPage: String?)
