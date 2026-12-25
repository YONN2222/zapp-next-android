package com.yonn2222.zapp.ui.components

import com.yonn2222.zapp.data.catalog.Broadcaster
import com.yonn2222.zapp.data.catalog.CatalogItem
import com.yonn2222.zapp.data.catalog.CatalogItemKind

internal val previewItem = CatalogItem(
	id = "1",
	source = Broadcaster.Ard,
	kind = CatalogItemKind.Series,
	title = "Charité",
	subtitle = "Historienserie, 5 Staffeln",
	channel = "ARD"
)
