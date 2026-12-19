package dev.lucasangelo.thoughtcabinet.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalGridApi
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.GridFlow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import dev.lucasangelo.thoughtcabinet.MainApplication
import dev.lucasangelo.thoughtcabinet.R
import dev.lucasangelo.thoughtcabinet.data.CommentEntity
import dev.lucasangelo.thoughtcabinet.data.PersonaEntity
import dev.lucasangelo.thoughtcabinet.data.PostEntity
import dev.lucasangelo.thoughtcabinet.data.PostType
import dev.lucasangelo.thoughtcabinet.ui.screen.edit.EditPostRoute
import dev.lucasangelo.thoughtcabinet.ui.screen.inspect.InspectMediaListRoute
import dev.lucasangelo.thoughtcabinet.ui.screen.inspect.InspectPersonaRoute
import dev.lucasangelo.thoughtcabinet.ui.screen.inspect.InspectPostRoute
import dev.lucasangelo.thoughtcabinet.util.LinkMetadata
import dev.lucasangelo.thoughtcabinet.util.adaptToTheme
import dev.lucasangelo.thoughtcabinet.util.fetchLinkMetadata
import dev.lucasangelo.thoughtcabinet.util.formatInstant
import dev.lucasangelo.thoughtcabinet.util.mediaDir
import dev.lucasangelo.thoughtcabinet.util.saveBitmapToCache
import dev.lucasangelo.thoughtcabinet.util.saveMediaToLocalStorage
import dev.lucasangelo.thoughtcabinet.util.shareImage
import dev.lucasangelo.thoughtcabinet.viewmodel.PostViewModel
import io.github.kdroidfilter.composemediaplayer.AudioMode
import io.github.kdroidfilter.composemediaplayer.InterruptionMode
import io.github.kdroidfilter.composemediaplayer.VideoPlayerSurface
import io.github.kdroidfilter.composemediaplayer.rememberVideoPlayerState
import kotlinx.coroutines.launch
import java.io.File

val postItemSpacing = 16.dp
val postIconSize = 54.dp

@Composable
fun Post(
    isStandalone: Boolean,
    postId: Long,
    thoughts: Map<Long, PostEntity>,
    comments: Map<Long, CommentEntity>? = null,
    crowd: Map<Long, PersonaEntity>,
    onPostDeleted: () -> Unit = {},
    onCommentRequested: (PostEntity) -> Unit,
    rootNavController: NavController,
    modifier: Modifier = Modifier,
    isSimplified: Boolean = false,
) {
    val context = LocalContext.current
    val application = context.applicationContext as MainApplication
    val viewModel: PostViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PostViewModel(application.repository) }
        }
    )

    val onDeletionRequest: (PostEntity) -> Unit = {
        viewModel.deletePost(it)
        onPostDeleted()
    }
    val onBlockPersonaRequest: (PersonaEntity) -> Unit = {
        viewModel.blockPersona(it)
    }
    val onLikeRequested: (PostEntity) -> Unit = {
        viewModel.likePost(it)
    }
    val onBookmarkRequested: (PostEntity) -> Unit = {
        viewModel.bookmarkPost(it)
    }

    val postEntity = thoughts[postId] ?: return
    val authorEntity = crowd[postEntity.authorId] ?: return
    val repostChain = remember(postId, thoughts, crowd) {
        buildMap {
            var current = postEntity
            while (current.repostOf != null) {
                val repost = thoughts[current.repostOf] ?: break
                val author = crowd[repost.authorId] ?: break
                put(repost, author)
                current = repost
            }
        }
    }

    val graphicsLayer = rememberGraphicsLayer()
    val captureModifier = modifier.drawWithContent {
        graphicsLayer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(graphicsLayer)
    }

    var backgroundColor by remember { mutableStateOf(Color.Black) }
    backgroundColor = Color(authorEntity.colorTheme).adaptToTheme()
    if (!isSimplified)
        Column(captureModifier.fillMaxWidth()) {
            repostChain.entries.reversed().forEach { entry ->
                val repostBackgroundColor = Color(entry.value.colorTheme).adaptToTheme()
                PostHeader(
                    entry.value,
                    entry.key,
                    showOptions = false,
                    onDeletionRequest,
                    onBlockPersonaRequest,
                    rootNavController,
                    onClickRoute =
                        if (!isStandalone)
                            InspectPostRoute(postEntity.id)
                        else
                            InspectPostRoute(entry.value.id),
                    modifier = Modifier.background(repostBackgroundColor)
                )

                PostContent(
                    entry.key,
                    rootNavController,
                    modifier = Modifier.background(repostBackgroundColor)
                )
            }

            PostHeader(
                authorEntity,
                postEntity,
                onDeletionRequest = onDeletionRequest,
                onBlockPersonaRequest = onBlockPersonaRequest,
                rootNavController = rootNavController,
                onClickRoute =
                    if (!isStandalone)
                        InspectPostRoute(postEntity.id)
                    else
                        null,
                modifier = Modifier.background(backgroundColor)
            )

            PostContent(
                postEntity,
                rootNavController,
                isSimplified,
                modifier = Modifier.background(backgroundColor)
            )

            PostActions(
                isStandalone,
                postEntity,
                onLikeRequested,
                onBookmarkRequested,
                onCommentRequested,
                rootNavController,
                graphicsLayer,
                modifier = Modifier.background(backgroundColor)
            )

            if (comments != null && !isStandalone) {
                PostComments(
                    comments = remember(postId, comments) {
                        comments.values.filter { it.postId == postId }
                    },
                    crowd = crowd,
                    onLikeRequested = { viewModel.likeComment(it) },
                    modifier = Modifier.background(backgroundColor)
                )
            }
        }
    else
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.Start,
            modifier = modifier
                .fillMaxWidth()
                .background(backgroundColor)
                .clickable(onClick = {
                    rootNavController.navigate(InspectPostRoute(postEntity.id))
                })
        ) {
            PersonaProfilePicture(
                authorEntity.profilePic,
                modifier = Modifier
                    .padding(postItemSpacing)
                    .size(postIconSize)
                    .clickable(onClick = {
                        rootNavController.navigate(InspectPersonaRoute(authorEntity.id))
                    })
            )

            PostContent(
                postEntity,
                rootNavController,
                isSimplified,
                Modifier
            )
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostHeader(
    authorEntity: PersonaEntity,
    postEntity: PostEntity,
    showOptions: Boolean = true,
    onDeletionRequest: (PostEntity) -> Unit,
    onBlockPersonaRequest: (PersonaEntity) -> Unit,
    rootNavController: NavController,
    onClickRoute: Any?,
    modifier: Modifier,
) {
    var showOptionsModal by remember { mutableStateOf(false) }
    var showDeletionRequest by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(postItemSpacing)
            .clickable(onClick = {
                if (onClickRoute != null)
                    rootNavController.navigate(onClickRoute)
            })
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(postItemSpacing)
        ) {

            PersonaProfilePicture(
                authorEntity.profilePic,
                modifier = Modifier
                    .size(postIconSize)
                    .clickable(onClick = {
                        rootNavController.navigate(InspectPersonaRoute(authorEntity.id))
                    })
            )

            Column {
                Text(
                    text = authorEntity.name,
                )

                Text(
                    text = buildString {
                        append(formatInstant(postEntity.createdAt, "MMMM d")
                            .replaceFirstChar { it.titlecase() })
                        if (postEntity.updatedAt != null) {
                            append(" ∙ ")
                            append(stringResource(R.string.edited))
                        }
                    },
                    color = MaterialTheme.colorScheme.onBackground.copy(0.5f)
                )
            }
        }

        if (showOptions)
            Icon(
                painter = painterResource(R.drawable.icon_more),
                contentDescription = stringResource(R.string.options),
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = { showOptionsModal = true })
            )
    }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val onDismissRequest: () -> Unit = {
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            showOptionsModal = false
        }
    }
    if (showOptionsModal) {
        ModalBottomSheet(
            sheetState = sheetState,
            onDismissRequest = onDismissRequest,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CleanIconButton(
                    action = stringResource(R.string.edit),
                    icon = R.drawable.icon_edit,
                    onClick = {
                        rootNavController.navigate(
                            EditPostRoute(postEntity.id, postEntity.repostOf)
                        )
                        onDismissRequest()
                    }
                )
                CleanIconButton(
                    action = stringResource(R.string.delete),
                    icon = R.drawable.icon_delete,
                    color = Color.Red,
                    onClick = {
                        showDeletionRequest = true
                        onDismissRequest()
                    },
                )

                Icon(
                    painter = painterResource(R.drawable.divider_horizontal),
                    contentDescription = null,
                    modifier = Modifier
                        .size(54.dp)
                )

                CleanIconButton(
                    action = if (authorEntity.blocked) stringResource(R.string.unblock_persona) else stringResource(R.string.block_persona),
                    icon = R.drawable.icon_block,
                    onClick = {
                        onBlockPersonaRequest(authorEntity)
                        onDismissRequest()
                    },
                )

                if (postEntity.media.isNotEmpty())
                    CleanIconButton(
                        action = stringResource(R.string.save_media_to_local_storage),
                        icon = R.drawable.icon_copy,
                        onClick = {
                            postEntity.media.forEach { coroutineScope.launch {
                                saveMediaToLocalStorage(
                                    context,
                                    sourceFile = File(context.filesDir, mediaDir + it),
                                    fileName = it
                                )
                            } }
                            onDismissRequest()
                        },
                    )
            }
        }
    }
    if (showDeletionRequest) {
        DeleteConfirmationDialog(
            text = stringResource(R.string.delete_post_warning),
            onDismiss = { showDeletionRequest = false },
            onConfirm = { onDeletionRequest(postEntity) }
        )
    }
}

@Composable
fun PostContent(
    postEntity: PostEntity,
    rootNavController: NavController,
    isSimplified: Boolean = false,
    modifier: Modifier,
) {
    val onMediaClicked: (List<String>, Int) -> Unit = { list, startAt ->
        rootNavController.navigate(InspectMediaListRoute(list, startAt))
    }

    when (postEntity.type) {
        PostType.NOTE -> {
            PostContentNote(
                postEntity,
                onMediaClicked,
                isSimplified,
                modifier
            )
        }
        PostType.REEL -> {
            PostContentReel(
                postEntity,
                onMediaClicked,
                isSimplified,
                modifier
            )
        }
        PostType.LINK -> {
            PostContentLink(
                postEntity,
            )
        }
    }
}
@OptIn(ExperimentalGridApi::class)
@Composable
fun PostContentNote(
    postEntity: PostEntity,
    onMediaClicked: (List<String>, Int) -> Unit,
    isSimplified: Boolean,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        SelectionContainer {
            Text(
                text = postEntity.content,
                modifier = Modifier
                    .padding(horizontal = postItemSpacing * 2)
                    .then(
                        other =
                            if (postEntity.media.isEmpty())
                                Modifier.padding(vertical = postItemSpacing * 2)
                            else
                                if (isSimplified)
                                    Modifier.padding(vertical = postItemSpacing * 2)
                                else
                                    Modifier.padding(bottom = postItemSpacing)
                    )
            )
        }

        val context = LocalContext.current
        if (postEntity.media.isNotEmpty())
            if (postEntity.media.size > 1)
                Grid(
                    config = {
                        repeat(2){ column(0.5f) }
                        gap(0.dp)
                        flow = GridFlow.Row
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    postEntity.media.forEachIndexed { index, media ->
                        PostContentMediaItem(
                            mediaFile = remember(media) {
                                File(context.filesDir, mediaDir + media)
                            },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .clickable(onClick = { onMediaClicked(postEntity.media, index) })
                                .aspectRatio(1f / 1f)
                        )
                    }
                }
            else
                PostContentMediaItem(
                    mediaFile = remember(postEntity.media[0]) {
                        File(context.filesDir, mediaDir + postEntity.media[0])
                    },
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = { onMediaClicked(postEntity.media, 0) })
                )
    }
}
@Composable
fun PostContentReel(
    postEntity: PostEntity,
    onMediaClicked: (List<String>, Int) -> Unit,
    isSimplified: Boolean,
    modifier: Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(postItemSpacing*2),
        modifier = modifier.fillMaxWidth()
    ) {
        val context = LocalContext.current
        val pagerState = rememberPagerState(pageCount = { postEntity.media.size })
        if (postEntity.media.size > 1)
            Box {
                HorizontalPager(
                    pagerState,
                    modifier = Modifier.aspectRatio(1f/1f)
                ) { page ->
                    PostContentMediaItem(
                        mediaFile = remember(postEntity.media[page]) {
                            File(context.filesDir, mediaDir + postEntity.media[page])
                        },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = { onMediaClicked(postEntity.media, page) })
                    )
                }

                if (postEntity.media.size > 1)
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .wrapContentHeight()
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                    ) {
                        repeat(pagerState.pageCount) { iteration ->
                            Box(
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        color =
                                            if (pagerState.currentPage == iteration)
                                                MaterialTheme.colorScheme.onBackground
                                            else
                                                MaterialTheme.colorScheme.onBackground.copy(0.25f)
                                    )
                            )
                        }
                    }
            }
        else
            PostContentMediaItem(
                mediaFile = remember(postEntity.media[0]) {
                    File(context.filesDir, mediaDir + postEntity.media[0])
                },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = { onMediaClicked(postEntity.media, 0) })
            )

        if (postEntity.content.isNotEmpty())
            SelectionContainer {
                Text(
                    text = postEntity.content,
                    modifier =
                        if (isSimplified)
                            Modifier.padding(all = postItemSpacing*2)
                        else
                            Modifier.padding(horizontal = postItemSpacing*2)
                )
            }
    }
}
@Composable
fun PostContentLink(
    postEntity: PostEntity,
) {
    val uriHandler = LocalUriHandler.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clickable(onClick = {
                try {
                    uriHandler.openUri(postEntity.content)
                } catch (e: Exception) {
                }
            })
    ) {
        var linkMetadata by remember(postEntity.content) { mutableStateOf<LinkMetadata?>(null) }

        val context = LocalContext.current
        LaunchedEffect(postEntity.content) {
            linkMetadata = fetchLinkMetadata(postEntity.content, context)
        }

        AsyncImage(
            model = linkMetadata?.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .alpha(0.5f)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = '[' + (linkMetadata?.title ?: stringResource(R.string.loading)) + ']',
                modifier = Modifier.width(250.dp)
            )
            Icon(
                painter = painterResource(R.drawable.icon_redirect),
                contentDescription = stringResource(R.string.open_link),
                modifier = Modifier
                    .size(postIconSize)
            )
        }

    }
}

@Composable
fun PostContentMediaItem(
    mediaFile: File,
    contentScale: ContentScale,
    modifier: Modifier
) {
    if (mediaFile.extension == "mp4") {
        val playerState = rememberVideoPlayerState( audioMode = AudioMode(
            interruptionMode = InterruptionMode.MixWithOthers
        ) )
        LaunchedEffect(mediaFile) {
            playerState.volume = 0f
            playerState.loop = true
            playerState.openUri(mediaFile.path)
        }
        VideoPlayerSurface(
            playerState = playerState,
            contentScale = // BUG
                if (contentScale == ContentScale.Crop)
                    ContentScale.Fit
                else
                    contentScale,
            modifier = modifier
        )
    } else {
        AsyncImage(
            model = mediaFile,
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun PostActions(
    isStandalone: Boolean,
    postEntity: PostEntity,
    onLikeRequested: (PostEntity) -> Unit,
    onBookmarkRequested: (PostEntity) -> Unit,
    onCommentRequested: (PostEntity) -> Unit,
    rootNavController: NavController,
    graphicsLayer: GraphicsLayer,
    modifier: Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val haptic = LocalHapticFeedback.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(postItemSpacing)
    ) {
        if (!isStandalone)
            Icon(
                painter = painterResource(R.drawable.icon_comment),
                contentDescription = stringResource(R.string.comment),
                modifier = Modifier
                    .size(postIconSize)
                    .clickable(onClick = { onCommentRequested(postEntity) })
            )
        Icon(
            painter =
                if (postEntity.liked)
                    painterResource(R.drawable.icon_hearted)
                else
                    painterResource(R.drawable.icon_heart),
            contentDescription = stringResource(R.string.like),
            modifier = Modifier
                .size(postIconSize)
                .clickable(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    onLikeRequested(postEntity)
                })
        )
        Icon(
            painter = painterResource(R.drawable.icon_repost),
            contentDescription = stringResource(R.string.repost),
            modifier = Modifier
                .size(postIconSize)
                .clickable(onClick = {
                    rootNavController.navigate(
                        EditPostRoute(null, repostOf = postEntity.id)
                    )
                })
        )
        Icon(
            painter =
                if (postEntity.bookmarked)
                    painterResource(R.drawable.icon_bookmarked)
                else
                    painterResource(R.drawable.icon_bookmark),
            contentDescription = stringResource(R.string.bookmark),
            modifier = Modifier
                .size(postIconSize)
                .clickable(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    onBookmarkRequested(postEntity)
                })
        )
        Icon(
            painter = painterResource(R.drawable.icon_share),
            contentDescription = stringResource(R.string.share),
            modifier = Modifier
                .size(postIconSize)
                .clickable(onClick = { coroutineScope.launch {
                    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                    shareImage(
                        context,
                        uri = saveBitmapToCache(
                            context,
                            bitmap
                        )
                    )
                } } )
        )
    }
}

@Composable
fun PostComments(
    comments: List<CommentEntity>,
    crowd: Map<Long, PersonaEntity>,
    onLikeRequested: (CommentEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = postItemSpacing)
            .padding(bottom = postItemSpacing)
    ) {
        comments.forEach { comment ->
            val author = crowd[comment.authorId] ?: return@forEach
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PersonaProfilePicture(
                    author.profilePic,
                    modifier = Modifier.size(48.dp)
                )
                SelectionContainer(Modifier.weight(1f)) {
                    Text(comment.content)
                }
                Icon(
                    painter = painterResource(
                        if (comment.liked) R.drawable.icon_hearted else R.drawable.icon_heart
                    ),
                    contentDescription = stringResource(R.string.like),
                    modifier = Modifier
                        .size(48.dp)
                        .clickable {
                            onLikeRequested(comment)
                        }
                )
            }
        }
    }
}