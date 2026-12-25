package com.linkdrop.app.feature.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.linkdrop.app.core.designsystem.ExpressiveConnectedToggleRow
import com.linkdrop.app.core.designsystem.MediaTypeBadge
import com.linkdrop.app.core.designsystem.PlatformPill
import com.linkdrop.app.core.designsystem.formatBytes
import com.linkdrop.app.core.designsystem.formatDuration
import com.linkdrop.app.core.designsystem.linkDropCardBorder
import com.linkdrop.app.domain.model.ExtractedPost
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.MediaVariant
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaPreviewCard(
    post: ExtractedPost,
    selectedItemIndices: Set<Int>,
    selectedVariantsByIndex: Map<Int, MediaVariant>,
    convertGifToRealGif: Boolean,
    onToggleItem: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onSelectVariant: (Int, MediaVariant) -> Unit,
    onToggleGifMode: (Boolean) -> Unit,
    onDownloadClick: () -> Unit,
    onDownloadMaxQuality: () -> Unit,
    onDownloadAsRealGif: () -> Unit,
    onCopyDirectUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { post.items.size })
    val scope = rememberCoroutineScope()
    val currentItem = post.items.getOrElse(pagerState.currentPage) { post.items.first() }
    val currentVariant = selectedVariantsByIndex[currentItem.index] ?: currentItem.bestVariant
    val hasAnyGif = post.items.any { it.type == MediaType.GIF && it.isGifSourceMp4 }
    var splitMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        border = linkDropCardBorder(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: author + platform pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!post.authorAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = post.authorAvatarUrl,
                            contentDescription = post.authorName,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = post.authorName ?: post.authorHandle ?: "Mídia encontrada",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!post.authorHandle.isNullOrBlank() && post.authorHandle != post.authorName) {
                            Text(
                                text = post.authorHandle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                PlatformPill(platform = post.platform)
            }

            if (!post.caption.isNullOrBlank()) {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Carousel Pager
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = post.items[page]
                    val isSelected = item.index in selectedItemIndices
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onToggleItem(item.index) }
                    ) {
                        AsyncImage(
                            model = item.thumbnailUrl.ifBlank { item.bestVariant.url },
                            contentDescription = "Prévia da mídia ${page + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f))
                                    )
                                )
                        )

                        // Media Type + Duration badge
                        val extra = formatDuration(item.durationSeconds)?.let { "${item.type.displayName} • $it" }
                        MediaTypeBadge(
                            mediaType = item.type,
                            extraText = extra,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        )

                        // Selection toggle badge
                        val checkColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f),
                            label = "selectionBadge"
                        )
                        Surface(
                            shape = CircleShape,
                            color = checkColor,
                            contentColor = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selecionado" else "Não selecionado",
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }

                if (post.items.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${post.items.size}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Carousel selection strip if multiple items
            if (post.items.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Carrossel • ${selectedItemIndices.size} de ${post.items.size} selecionados",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            if (selectedItemIndices.size == post.items.size) onClearSelection() else onSelectAll()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(if (selectedItemIndices.size == post.items.size) "Limpar" else "Selecionar todos")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(post.items, key = { _, it -> it.index }) { pageIdx, item ->
                        val isSelected = item.index in selectedItemIndices
                        val isFocused = item.index == currentItem.index
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isFocused) 2.5.dp else if (isSelected) 1.5.dp else 1.dp,
                                color = when {
                                    isFocused -> MaterialTheme.colorScheme.primary
                                    isSelected -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .size(62.dp)
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(pageIdx) }
                                }
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = item.thumbnailUrl.ifBlank { item.bestVariant.url },
                                    contentDescription = "Miniatura ${item.index + 1}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(16.dp)
                                            .background(Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quality / Resolution connected ToggleButton row
            if (currentItem.variants.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (post.items.size > 1) "Qualidade do item #${currentItem.index + 1}" else "Qualidade",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpressiveConnectedToggleRow(
                        options = currentItem.variants.take(4),
                        selectedOption = currentVariant,
                        onSelect = { onSelectVariant(currentItem.index, it) },
                        labelProvider = { variant ->
                            val size = formatBytes(variant.estimatedBytes)
                            if (size.isNotEmpty()) "${variant.label} • $size" else variant.label
                        }
                    )
                }
            }

            // GIF format chooser (MP4 vs real .GIF via FFmpeg)
            if (hasAnyGif) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Formato do GIF do X",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpressiveConnectedToggleRow(
                        options = listOf(false, true),
                        selectedOption = convertGifToRealGif,
                        onSelect = onToggleGifMode,
                        labelProvider = { asGif ->
                            if (asGif) ".GIF real (FFmpeg)" else "MP4 (Original)"
                        }
                    )
                }
            }

            // Expressive SplitButton primary download action
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val selectedCount = selectedItemIndices.size
                val ctaLabel = when {
                    selectedCount == 0 -> "Selecione ao menos 1 item"
                    selectedCount == 1 -> "Baixar agora"
                    else -> "Baixar $selectedCount itens"
                }

                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.LeadingButton(
                            onClick = onDownloadClick,
                            enabled = selectedCount > 0
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                            )
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                            Text(
                                text = ctaLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    },
                    trailingButton = {
                        Box {
                            SplitButtonDefaults.TrailingButton(
                                checked = splitMenuExpanded,
                                onCheckedChange = { splitMenuExpanded = it },
                                enabled = selectedCount > 0
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Mais opções de download"
                                )
                            }

                            DropdownMenu(
                                expanded = splitMenuExpanded,
                                onDismissRequest = { splitMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Baixar em qualidade máxima") },
                                    leadingIcon = { Icon(Icons.Rounded.HighQuality, contentDescription = null) },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onDownloadMaxQuality()
                                    }
                                )
                                if (hasAnyGif) {
                                    DropdownMenuItem(
                                        text = { Text("Converter GIF para .gif real") },
                                        leadingIcon = { Icon(Icons.Rounded.GifBox, contentDescription = null) },
                                        onClick = {
                                            splitMenuExpanded = false
                                            onDownloadAsRealGif()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Copiar link direto do item") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onCopyDirectUrl(currentVariant.url)
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
    }
}
