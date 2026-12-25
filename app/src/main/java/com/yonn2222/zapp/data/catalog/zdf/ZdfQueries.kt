package com.yonn2222.zapp.data.catalog.zdf

/* The server rejects unused fragments and unknown fields. */

private const val VIDEO_FRAGMENTS = """
fragment Img on ImagePropertyConnection { layouts { dim384X216 dim768X432 dim1280X720 dim1920X1080 } }
fragment Vid on Video {
	canonical title editorialDate contentType currentMediaType
	teaser { title description imageWithoutLogo { ...Img } }
	episodeInfo { episodeNumber }
	smartCollection { title }
	contentOwner { title }
	availability { fskBlocked vod { visibleTo fsk } }
	currentMedia { nodes {
		ptmdTemplate
		... on VodMedia { vodMediaType duration geoLocation }
		... on LiveMedia { tvService }
	} }
}
"""

private const val TEASER_FRAGMENTS = VIDEO_FRAGMENTS + """
fragment Teaser on TeaserDocument {
	__typename
	... on Video { ...Vid }
	... on ISmartCollection { canonical title teaser { title description imageWithoutLogo { ...Img } } contentOwner { title } }
	... on ISeriesSmartCollection { countSeasons }
	... on MovieSmartCollection { video { ...Vid } }
}
"""

const val ZDF_HOME_QUERY = """
query Home(${'$'}canonical: String!, ${'$'}rows: Int, ${'$'}teasers: Int) {
	curatedCollectionByCanonical(canonical: ${'$'}canonical) {
		modules(first: ${'$'}rows) { nodes {
			__typename
			... on StaticHorizontalCluster { id title items(first: ${'$'}teasers) { nodes { ...Teaser } } }
		} }
	}
}
""" + TEASER_FRAGMENTS

const val ZDF_CATEGORY_QUERY = """
query Category(${'$'}collectionId: String!, ${'$'}input: MetaCollectionContentInput!) {
	metaCollectionContent(collectionId: ${'$'}collectionId, input: ${'$'}input) {
		tabs { id label }
		pageInfo { hasNextPage endCursor }
		smartCollections { ...Teaser }
	}
}
""" + TEASER_FRAGMENTS

const val ZDF_SERIES_QUERY = """
query Series(${'$'}canonical: String!) {
	smartCollectionByCanonical(canonical: ${'$'}canonical) {
		teaser { description }
		... on ISeriesSmartCollection {
			seasonList: seasons { nodes { number title } }
		}
	}
}
"""

const val ZDF_EPISODES_QUERY = """
query Episodes(
	${'$'}canonical: String!, ${'$'}seasonIndex: Int!, ${'$'}first: Int!, ${'$'}after: Cursor, ${'$'}direction: OrderByDirection!
) {
	smartCollectionByCanonical(canonical: ${'$'}canonical) {
		... on ISeriesSmartCollection {
			seasons(first: 1, offset: ${'$'}seasonIndex) { nodes {
				episodes(
					first: ${'$'}first, after: ${'$'}after, sortBy: [{field: EDITORIAL_DATE, direction: ${'$'}direction}]
				) {
					pageInfo { hasNextPage endCursor }
					nodes { ...Vid }
				}
			} }
		}
	}
}
""" + VIDEO_FRAGMENTS

const val ZDF_VIDEO_QUERY = """
query Video(${'$'}canonical: String!) {
	videoByCanonical(canonical: ${'$'}canonical) { ...Vid sharingUrl }
}
""" + VIDEO_FRAGMENTS

const val ZDF_SEARCH_QUERY = """
query Search(${'$'}query: String!, ${'$'}first: Int, ${'$'}after: Cursor, ${'$'}filters: SearchFilters) {
	searchDocuments(query: ${'$'}query, first: ${'$'}first, after: ${'$'}after, filters: ${'$'}filters) {
		pageInfo { hasNextPage endCursor }
		results { item { ...Teaser } }
	}
}
""" + TEASER_FRAGMENTS
