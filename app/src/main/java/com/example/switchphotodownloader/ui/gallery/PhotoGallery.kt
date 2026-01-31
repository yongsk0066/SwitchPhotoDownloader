package com.example.switchphotodownloader.ui.gallery

import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import kotlin.math.roundToInt

// 셀 설정
data class PhotoCellConfig(
    val weight: Float
)

// 행 패턴 (행 전체 aspectRatio + 각 셀 설정)
data class RowPattern(
    val aspectRatio: Float,
    val cells: List<PhotoCellConfig>
)

// 행 데이터 (사진 목록, 패턴)
data class RowData(
    val photos: List<Uri>,
    val pattern: RowPattern
)

// 곡률 설정
private val CORNER_RADIUS_NORMAL = 24.dp
private val CORNER_RADIUS_EXPANDED = 0.dp

// 최대 높이 제한
private val MAX_ROW_HEIGHT = 300.dp

// 행 패턴 정의
private val rowPatterns = listOf(
    RowPattern(aspectRatio = 16f / 9f, listOf(PhotoCellConfig(1f))),
    RowPattern(aspectRatio = 7f / 3f, listOf(PhotoCellConfig(3f), PhotoCellConfig(4f))),
    RowPattern(aspectRatio = 7f / 3f, listOf(PhotoCellConfig(4f), PhotoCellConfig(3f))),
    RowPattern(aspectRatio = 8f / 3f, listOf(PhotoCellConfig(3f), PhotoCellConfig(5f))),
    RowPattern(aspectRatio = 8f / 3f, listOf(PhotoCellConfig(5f), PhotoCellConfig(3f))),
    RowPattern(aspectRatio = 9f / 3f, listOf(PhotoCellConfig(3f), PhotoCellConfig(6f))),
    RowPattern(aspectRatio = 9f / 3f, listOf(PhotoCellConfig(6f), PhotoCellConfig(3f))),
    RowPattern(aspectRatio = 16f / 9f, listOf(PhotoCellConfig(1f)))
)

/**
 * 커스텀 갤러리 레이아웃
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoGallery(
    photos: List<Uri>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    listState: LazyListState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(
            ahead = 100.dp,
            behind = 100.dp
        )
    )
) {
    if (photos.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "아직 다운로드한 사진이 없습니다",
                color = Color.Gray
            )
        }
        return
    }

    // 선택된 사진 (확대 상태)
    var expandedPhoto by remember { mutableStateOf<Uri?>(null) }

    // 닫히는 중인 사진 (애니메이션 완료까지 zIndex 유지용)
    var closingPhoto by remember { mutableStateOf<Uri?>(null) }

    // 닫힐 때 애니메이션 시간 후 closingPhoto 초기화
    LaunchedEffect(closingPhoto) {
        if (closingPhoto != null) {
            kotlinx.coroutines.delay(400) // 애니메이션 시간
            closingPhoto = null
        }
    }

    // 각 사진의 bounds 저장
    val photoBounds = remember { mutableStateMapOf<Uri, Rect>() }

    // 사진을 행별로 그룹화
    val photoRows = remember(photos) { buildPhotoRows(photos.drop(1)) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = constraints.maxWidth.toFloat()
        val screenHeight = constraints.maxHeight.toFloat()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = false },
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            // 확대 시 스크롤 비활성화
            userScrollEnabled = expandedPhoto == null
        ) {
            // 첫 번째 이미지 (4:5, 세로로 크게)
            item(key = "first_photo") {
                val isFirstExpanded = photos[0] == expandedPhoto
                val isFirstClosing = photos[0] == closingPhoto
                Box(
                    modifier = Modifier.zIndex(if (isFirstExpanded || isFirstClosing) 1f else 0f)
                ) {
                    GalleryImage(
                        uri = photos[0],
                        isExpanded = isFirstExpanded,
                        isClosing = isFirstClosing,
                        onClick = {
                            if (photos[0] == expandedPhoto) {
                                closingPhoto = photos[0]
                                expandedPhoto = null
                            } else {
                                expandedPhoto = photos[0]
                                closingPhoto = null
                            }
                        },
                        onBoundsChanged = { bounds ->
                            photoBounds[photos[0]] = bounds
                        },
                        screenWidth = screenWidth,
                        screenHeight = screenHeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 5f)
                    )
                }
            }

            // 나머지 이미지
            itemsIndexed(
                items = photoRows,
                key = { index, rowData -> rowData.photos.firstOrNull()?.toString() ?: index }
            ) { _, rowData ->
                val (rowPhotos, pattern) = rowData
                // 이 Row에 확대되거나 닫히는 중인 사진이 있는지 확인
                val hasExpandedOrClosingPhoto = rowPhotos.any { it == expandedPhoto || it == closingPhoto }

                Row(
                    modifier = Modifier
                        .zIndex(if (hasExpandedOrClosingPhoto) 1f else 0f)
                        .fillMaxWidth()
                        .aspectRatio(pattern.aspectRatio)
                        .heightIn(max = MAX_ROW_HEIGHT),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rowPhotos.forEachIndexed { cellIndex, photo ->
                        val cellConfig = pattern.cells.getOrElse(cellIndex) {
                            PhotoCellConfig(1f)
                        }

                        GalleryImage(
                            uri = photo,
                            isExpanded = photo == expandedPhoto,
                            isClosing = photo == closingPhoto,
                            onClick = {
                                if (photo == expandedPhoto) {
                                    closingPhoto = photo
                                    expandedPhoto = null
                                } else {
                                    expandedPhoto = photo
                                    closingPhoto = null
                                }
                            },
                            onBoundsChanged = { bounds ->
                                photoBounds[photo] = bounds
                            },
                            screenWidth = screenWidth,
                            screenHeight = screenHeight,
                            modifier = Modifier
                                .weight(cellConfig.weight)
                                .fillMaxHeight()
                        )
                    }

                    // 사진이 패턴보다 적을 경우 빈 공간 채우기
                    if (rowPhotos.size < pattern.cells.size) {
                        val remainingWeight = pattern.cells.drop(rowPhotos.size)
                            .sumOf { it.weight.toDouble() }.toFloat()
                        if (remainingWeight > 0) {
                            Box(modifier = Modifier.weight(remainingWeight))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 갤러리 이미지 아이템
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GalleryImage(
    uri: Uri,
    isExpanded: Boolean,
    isClosing: Boolean,
    onClick: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    screenWidth: Float,
    screenHeight: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    // 크기 (클리핑 영향 없이 고정)
    var elementSize by remember { mutableStateOf(Size.Zero) }

    // 위치 (확대 시 화면 중앙 이동용)
    var elementCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    // 호환성을 위한 bounds (크기 + 위치 조합)
    val bounds = if (elementSize != Size.Zero) {
        Rect(
            left = elementCenter.x - elementSize.width / 2,
            top = elementCenter.y - elementSize.height / 2,
            right = elementCenter.x + elementSize.width / 2,
            bottom = elementCenter.y + elementSize.height / 2
        )
    } else Rect.Zero

    // 원본 이미지 크기 저장
    var originalImageSize by remember { mutableStateOf(Size.Zero) }

    // 원본 이미지 비율 계산
    val originalAspectRatio = if (originalImageSize.width > 0 && originalImageSize.height > 0) {
        originalImageSize.width / originalImageSize.height
    } else {
        if (elementSize.width > 0 && elementSize.height > 0) elementSize.width / elementSize.height else 1f
    }

    // 확대 시 목표 사이즈 계산 (가로 꽉 채움, 세로는 최대 80%)
    val maxExpandedHeight = screenHeight * 0.8f

    val expandedSize = run {
        // 가로 꽉 채우기
        val width = screenWidth
        val height = width / originalAspectRatio

        // 세로가 80% 넘으면 세로 기준으로 조정
        if (height > maxExpandedHeight) {
            Size(maxExpandedHeight * originalAspectRatio, maxExpandedHeight)
        } else {
            Size(width, height)
        }
    }

    // M3 Expressive motion으로 곡률 애니메이션
    val cornerRadius by animateDpAsState(
        targetValue = if (isExpanded) CORNER_RADIUS_EXPANDED else CORNER_RADIUS_NORMAL,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "cornerRadius"
    )

    // Shape 사이즈 애니메이션 (바운스 약간 줄이고, 시간 1.5배)
    val shapeWidth by animateFloatAsState(
        targetValue = if (isExpanded) expandedSize.width else elementSize.width,
        animationSpec = spring(
            dampingRatio = 0.65f,  // 기존 0.5 → 덜 바운싱
            stiffness = 250f      // 기존 400 → 더 느리게
        ),
        label = "shapeWidth"
    )

    val shapeHeight by animateFloatAsState(
        targetValue = if (isExpanded) expandedSize.height else elementSize.height,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = 250f
        ),
        label = "shapeHeight"
    )

    // 화면 중앙으로 이동할 offset 계산
    val targetOffsetX = if (isExpanded && bounds != Rect.Zero) {
        (screenWidth / 2) - bounds.center.x
    } else 0f

    val targetOffsetY = if (isExpanded && bounds != Rect.Zero) {
        (screenHeight / 2) - bounds.center.y
    } else 0f

    // 위치 애니메이션 (바운스 약간 줄이고, 시간 1.5배)
    val offsetX by animateFloatAsState(
        targetValue = targetOffsetX,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = 250f
        ),
        label = "offsetX"
    )

    val offsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = 250f
        ),
        label = "offsetY"
    )

    // 실제 크기가 결정되었는지 여부
    val hasBounds = elementSize != Size.Zero

    // 갤러리 레이아웃 공간 유지 (바깥 Box)
    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                // 크기는 coordinates.size로 고정 (클리핑 영향 없음)
                elementSize = Size(
                    coordinates.size.width.toFloat(),
                    coordinates.size.height.toFloat()
                )
                // 위치는 boundsInRoot()의 center 사용
                val rootBounds = coordinates.boundsInRoot()
                elementCenter = rootBounds.center
                onBoundsChanged(bounds)
            }
            .graphicsLayer { clip = false }
            .zIndex(if (isExpanded || isClosing) 1f else 0f),
        contentAlignment = Alignment.Center
    ) {
        // 반투명 배경 오버레이 (뷰포트 전체, 이미지 뒤에 렌더링)
        val bgAlpha by animateFloatAsState(
            targetValue = if (isExpanded) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.65f,
                stiffness = 250f
            ),
            label = "bgAlpha"
        )

        if (hasBounds && (isExpanded || isClosing || bgAlpha > 0.01f)) {
            // 배경을 화면 중앙에 고정하기 위한 offset
            val bgOffsetX = (screenWidth / 2) - elementCenter.x
            val bgOffsetY = (screenHeight / 2) - elementCenter.y

            Box(
                modifier = Modifier
                    .requiredSize(
                        width = with(density) { screenWidth.toDp() },
                        height = with(density) { screenHeight.toDp() }
                    )
                    .offset { IntOffset(bgOffsetX.roundToInt(), bgOffsetY.roundToInt()) }
                    .graphicsLayer { alpha = bgAlpha }
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onClick)
            )
        }

        // 이미지 Box
        Box(
            modifier = Modifier
                .then(
                    if (hasBounds) {
                        Modifier.requiredSize(
                            width = with(density) { shapeWidth.coerceAtLeast(1f).toDp() },
                            height = with(density) { shapeHeight.coerceAtLeast(1f).toDp() }
                        )
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)))
                .clickable(onClick = onClick)
        ) {
            AsyncImage(
                model = uri,
                contentDescription = null,
                onState = { state ->
                    if (state is AsyncImagePainter.State.Success) {
                        val drawable = state.result.drawable
                        originalImageSize = Size(
                            drawable.intrinsicWidth.toFloat(),
                            drawable.intrinsicHeight.toFloat()
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // 디버그 정보
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(4.dp)
            ) {
                Text(
                    text = "orig: ${originalImageSize.width.toInt()}x${originalImageSize.height.toInt()}\n" +
                            "ratio: ${"%.2f".format(originalAspectRatio)}\n" +
                            "expand: ${expandedSize.width.toInt()}x${expandedSize.height.toInt()}\n" +
                            "shape: ${shapeWidth.toInt()}x${shapeHeight.toInt()}\n" +
                            "size: ${elementSize.width.toInt()}x${elementSize.height.toInt()}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private fun buildPhotoRows(photos: List<Uri>): List<RowData> {
    val rows = mutableListOf<RowData>()
    var currentIndex = 0
    var patternIndex = 0

    while (currentIndex < photos.size) {
        val pattern = rowPatterns[patternIndex % rowPatterns.size]
        val cellCount = pattern.cells.size
        val endIndex = minOf(currentIndex + cellCount, photos.size)
        val rowPhotos = photos.subList(currentIndex, endIndex)

        rows.add(RowData(rowPhotos, pattern))

        currentIndex = endIndex
        patternIndex++
    }

    return rows
}
