package dezz.status.widget.launcher.media;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Guards the touch split: surface opens the player, child controls keep their own actions. */
public final class MediaPanelInteractionContractTest {
    @Test public void panelSurfaceOpensTheSelectedOrRememberedPlayer() throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        assertTrue(source.contains("setOnClickListener(view ->"));
        assertTrue(source.contains("controls.openPlayer()"));
        assertFalse(source.contains("MediaAppLauncher.launchYandexMusic(getContext())"));
    }

    @Test public void mediaButtonsHaveTransparentBackgroundAndConsumeClick() throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        int buttonStart = source.indexOf("private ImageButton button(");
        int buttonEnd = source.indexOf("private void applySnapshot()", buttonStart);
        String button = source.substring(buttonStart, buttonEnd);
        assertTrue(button.contains("setBackgroundColor(Color.TRANSPARENT)"));
        assertTrue(button.contains("setOnClickListener(listener)"));
        assertFalse(button.contains("MediaAppLauncher.launchYandexMusic"));
    }

    @Test public void likeUsesRatingThenCapturedNotificationActionWithoutMsaverBroadcast()
            throws IOException {
        String controller = source("dezz/status/widget/launcher/LauncherMediaController.java");
        String listener = source("dezz/status/widget/MediaNotificationListener.java");
        String panel = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        assertTrue(controller.contains("PlaybackState.ACTION_SET_RATING"));
        assertTrue(controller.contains("Rating.newHeartRating("));
        assertTrue(controller.contains("sendMediaNotificationLike(commandPackage)"));
        assertTrue(listener.contains("MediaLikeActionPolicy.matchesNotificationAction"));
        assertTrue(panel.contains("R.drawable.ic_media_like"));
        assertFalse(controller.contains("PERFORM_LIKE"));
        assertFalse(listener.contains("new Intent(\"PERFORM_LIKE\")"));
    }

    @Test public void likeStateIsObservedMergedOptimisticallyAndRenderedAsFilledHeart()
            throws IOException {
        String controller = source("dezz/status/widget/launcher/LauncherMediaController.java");
        String listener = source("dezz/status/widget/MediaNotificationListener.java");
        String policy = source("dezz/status/widget/launcher/MediaLikeActionPolicy.java");
        String panel = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        assertTrue(listener.contains("class MediaNotificationLikeSnapshot"));
        assertTrue(listener.contains("@Nullable public final Boolean active"));
        assertTrue(listener.contains("interface MediaLikeObserver"));
        assertTrue(listener.contains("MediaLikeActionPolicy.displayHeart("));
        assertTrue(controller.contains("@Nullable public final Boolean liked"));
        assertTrue(controller.contains("pendingLikeTarget"));
        assertTrue(controller.contains("MediaLikeActionPolicy.keepPending("));
        assertTrue(controller.contains("Boolean displayedHeart = MediaLikeActionPolicy.displayHeart("));
        assertTrue(controller.contains(
                "latestMediaNotificationLike(commandPackage)"));
        assertTrue(controller.contains(
                "if (notificationState != null) displayedHeart = notificationState.active"));
        assertTrue(controller.contains("MediaLikeActionPolicy.nextHeartTarget("));
        assertTrue(controller.contains("setPendingLike(commandPackage, target)"));
        assertTrue(panel.contains("liked = state.liked"));
        assertTrue(panel.contains("R.drawable.ic_media_like_active"));
        assertTrue(resource("ic_media_like_active.xml").contains("favorite, 24px, wght400, fill1"));
        // Android 9's libcore rejects the host-JVM-only flag value 0x100 at class init. Keep the
        // Like matcher on its explicit code-point boundary implementation so that exact crash
        // cannot return unnoticed while Java 21 unit tests remain green.
        assertFalse(policy.contains("import java.util.regex.Pattern;"));
        assertFalse(policy.contains("Pattern.compile"));
    }

    @Test public void mediaButtonScaleChangesTheGlyphInsideTheCell() throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        int buttonStart = source.indexOf("private ImageButton button(");
        int buttonEnd = source.indexOf("private void applySnapshot()", buttonStart);
        String button = source.substring(buttonStart, buttonEnd);

        assertTrue(button.contains("int scalePercent"));
        assertTrue(button.contains("Math.round(dp(16) * 100f / Math.max(45, scalePercent))"));
        assertTrue(button.contains("value.setPadding(padding, padding, padding, padding)"));
        assertFalse(button.contains("value.setPadding(dp(16), dp(16), dp(16), dp(16))"));
    }

    @Test public void volumeUsesSharedMusicStreamWithoutViewBinderReads() throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        String controller = source("dezz/status/widget/launcher/LauncherMediaController.java");
        assertTrue(source.contains("controls.setVolumePercent(percent)"));
        assertFalse(source.contains("getStreamVolume("));
        assertFalse(source.contains("getStreamMaxVolume("));
        assertFalse(source.contains("readSystemVolume("));
        assertTrue(source.contains("if (volume == null || !volume.isPressed()) volumePercent = state.volumePercent"));
        assertTrue(controller.contains("audioManager.setStreamVolume(AudioManager.STREAM_MUSIC"));
        assertTrue(controller.contains("android.media.VOLUME_CHANGED_ACTION"));
        assertTrue(controller.contains("VOLUME_QUERY_LANE.execute("));
        assertTrue(source.contains("class ResponsiveVolumeBar extends View"));
        assertTrue(source.contains("height * .28f"));
        assertTrue(source.contains("height * .22f"));
    }

    @Test public void progressAndVolumeFillTheirResizableFramesWithoutImplicitSurfaces()
            throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        assertTrue(source.contains("class ResponsiveProgressBar extends View"));
        assertTrue(source.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f"));
        assertTrue(source.contains("setBackground(null)"));
        assertTrue(source.contains("A launcher widget is only content plus its free geometry"));
        assertFalse(source.contains("root.setBackground(glassBackground("));
    }

    @Test public void progressIsAnInteractiveExactSessionSeekBarWithoutAThumb()
            throws IOException {
        String panel = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        String controller = source("dezz/status/widget/launcher/LauncherMediaController.java");
        String command = source("dezz/status/widget/launcher/MediaResumeCommand.java");
        int progressStart = panel.indexOf("class ResponsiveProgressBar extends View");
        int progressEnd = panel.indexOf("/** Touch-capable volume track", progressStart);
        String progress = panel.substring(progressStart, progressEnd);

        assertTrue(progress.contains("onTouchEvent(@NonNull MotionEvent event)"));
        assertTrue(progress.contains("handleUserTouch(event.getActionMasked(), event.getX()"));
        assertTrue(progress.contains("callback.onProgressCommitted(value)"));
        assertFalse(progress.contains("drawCircle"));
        assertFalse(progress.contains("drawOval"));
        assertTrue(panel.contains("controls.seekTo(positionMs)"));
        assertTrue(panel.contains("controls.finishSeek(positionMs)"));
        assertTrue(panel.contains("progress == null || !progress.isPressed()"));
        assertTrue(controller.contains("public void seekTo(long positionMs)"));
        assertTrue(command.contains("controller.getTransportControls().seekTo("));
        assertTrue(command.contains("A timeline position has no safe media-button fallback"));
    }

    @Test public void everySnapshotReappliesTrackArtworkAndPlayback() throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        int start = source.indexOf("public void setSnapshot(");
        int end = source.indexOf("/** Realistic content", start);
        String method = source.substring(start, end);
        assertTrue(method.contains("titleValue = state.title"));
        assertTrue(method.contains("artworkBitmap = state.artwork"));
        assertTrue(method.contains("playing = state.playing"));
        assertTrue(method.contains("applySnapshot()"));
    }

    @Test public void missingArtworkClearsOldBitmapWithoutPlaceholder() throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        int start = source.indexOf("private void applyArtwork()");
        int end = source.indexOf("private void applyPlayPause()", start);
        String artwork = source.substring(start, end);
        assertTrue(artwork.contains("artwork.setImageDrawable(null)"));
        assertTrue(artwork.contains("artwork.setBackground(null)"));
        assertFalse(artwork.contains("setImageResource"));
    }

    @Test public void artworkRadiusClipsTheImageWithoutAllocatingRoundedBitmaps()
            throws IOException {
        String panel = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        String settings = source("dezz/status/widget/MediaPanelSettingsActivity.java");

        assertTrue(panel.contains("artwork.setClipToOutline(config.artworkCornerRadiusPx > 0)"));
        assertTrue(panel.contains("outline.setRoundRect("));
        assertFalse(panel.contains("RoundedBitmapDrawable"));
        assertTrue(settings.contains("Скругление обложки"));
        assertTrue(settings.contains("config.setArtworkCornerRadiusPx(selected)"));
    }

    @Test public void transportControlsScheduleOnlyBoundedReconciliation() throws IOException {
        String source = source("dezz/status/widget/launcher/LauncherMediaController.java");
        assertTrue(source.contains("scheduleCommandReconcile()"));
        assertTrue(source.contains("COMMAND_RECONCILE_FAST_MS = 140L"));
        assertTrue(source.contains("COMMAND_RECONCILE_SETTLED_MS = 720L"));
        assertTrue(source.contains("COMMAND_RECONCILE_FINAL_MS = 2_400L"));
        assertTrue(source.contains("SESSION_REFRESH_PLAYING_MS = 2_500L"));
        assertTrue(source.contains("SESSION_REFRESH_PAUSED_MS = 20_000L"));
        assertTrue(source.contains(
                "mainHandler.postDelayed(commandReconcile, COMMAND_RECONCILE_FAST_MS)"));
        assertTrue(source.contains(
                "mainHandler.postDelayed(commandReconcile, COMMAND_RECONCILE_SETTLED_MS)"));
        assertTrue(source.contains(
                "mainHandler.postDelayed(commandReconcile, COMMAND_RECONCILE_FINAL_MS)"));
        assertTrue(source.contains("MediaStateFreshness.shouldRefreshSession("));
        assertTrue(source.contains("lastSessionRefreshElapsedMs = nowElapsed"));
        assertTrue(source.contains(
                "playing ? UI_TICK_MS : MEDIA_NOTIFICATION_REFRESH_MS"));
        assertTrue(source.contains("MEDIA_NOTIFICATION_REFRESH_MS = 2_000L"));
        assertTrue(source.contains("MediaNotificationListener.reconcileMediaNotifications()"));
    }

    @Test public void asyncArtworkUsesIndependentClocksAndTrackGate() throws IOException {
        String source = source("dezz/status/widget/launcher/LauncherMediaController.java");
        assertTrue(source.contains("contentChangedElapsedMs"));
        assertTrue(source.contains("playbackChangedElapsedMs"));
        assertTrue(source.contains("artworkChangedElapsedMs"));
        assertTrue(source.contains("if (!sameTrack(content, playback)) playback = content"));
        assertTrue(source.contains("if (!sameTrack(content, artwork)) artwork = content"));
        assertTrue(source.contains(
                "MediaState sessionArtwork = sameCorrelatedTrack(content, session)"));
        assertTrue(source.indexOf("replaceBroadcastState(state)")
                < source.indexOf("MediaBroadcastRepository.processAsync(context, intent, null)",
                source.indexOf("private void receiveBroadcast")));
        assertTrue(source.contains("boolean artworkChanged = previous == null"));
        assertTrue(source.contains("MediaStateFreshness.artworkChanged("));
        assertFalse(source.contains("MediaStateFreshness.shouldDisplaySessionArtwork("));
        assertTrue(source.contains("displayNotification == request"));
        assertTrue(source.contains("revision == sessionRevision"));
        assertTrue(source.contains("MediaStateFreshness.incomingArtworkWins("));
        assertTrue(source.contains("mixArtworkFingerprint"));
        assertTrue(source.contains(
                "MediaStateFreshness.changedAt(artworkChanged, receivedElapsed"));
    }

    @Test public void marqueeMovesOnlyItsCanvasAndNeverRelayoutsSiblingIcons()
            throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        String marquee = source("dezz/status/widget/MarqueeOutlineTextView.java");
        assertTrue(source.contains("MarqueeOutlineTextView"));
        assertTrue(source.contains("view.setMarqueeEnabled(marqueeEnabled)"));
        assertTrue(source.contains("view.setMarqueeText(value)"));
        assertFalse(source.contains("TextUtils.TruncateAt.MARQUEE"));
        assertFalse(source.contains("setMarqueeRepeatLimit"));
        assertFalse(source.contains("view.setSelected("));
        assertTrue(marquee.contains("Choreographer.FrameCallback"));
        assertTrue(marquee.contains("canvas.translate(contentLeft - scrollPx, layoutTop)"));
        assertTrue(marquee.contains("Layout layout = getLayout()"));
        assertTrue(marquee.contains("layout.draw(canvas)"));
        assertTrue(marquee.contains("postInvalidateOnAnimation()"));
        assertTrue(marquee.contains("MeasureSpec.EXACTLY"));
        assertTrue(marquee.contains("if (scrolling) return;"));
        assertFalse(marquee.contains("setScrollX(Math.round(scrollPx))"));
        String settings = source("dezz/status/widget/MediaPanelSettingsActivity.java");
        assertTrue(settings.contains("Прокручивать длинный текст"));
        assertTrue(settings.contains("config.setMarqueeEnabled(element.id, checked)"));
    }

    @Test public void positionTicksDoNotRebindStableArtworkOrPlaybackIcon()
            throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        int artworkStart = source.indexOf("private void applyArtwork()");
        int artworkEnd = source.indexOf("private void applyPlayPause()", artworkStart);
        String artwork = source.substring(artworkStart, artworkEnd);
        assertTrue(artwork.contains(
                "if (same && (renderedArtworkOwned || artworkBitmap == renderedArtworkBitmap))"));
        assertTrue(artwork.contains("sameArtwork(artworkBitmap, fingerprint,"));
        assertTrue(artwork.contains("artwork.setImageBitmap(displayBitmap)"));

        int playbackStart = artworkEnd;
        int playbackEnd = source.indexOf("private static boolean sameArtwork", playbackStart);
        String playback = source.substring(playbackStart, playbackEnd);
        assertTrue(playback.contains(
                "if (!playPauseRenderInitialized || renderedPlaying != playing)"));
        assertTrue(playback.contains(
                "if (!playPauseRenderInitialized || renderedPlayPauseTint != tint)"));
        assertFalse(playback.contains("playPause.setImageResource(playing\n"
                + "                    ? R.drawable.ic_media_pause : R.drawable.ic_media_play);\n"
                + "        playPause.setColorFilter"));
    }

    @Test public void artworkViewOwnsStableCopyOrRebindsEveryExternalReplacement()
            throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        int artworkStart = source.indexOf("private void applyArtwork()");
        int playbackStart = source.indexOf("private void applyPlayPause()", artworkStart);
        String artwork = source.substring(artworkStart, playbackStart);
        assertTrue(artwork.contains("copyArtworkForDisplay(artworkBitmap)"));
        assertTrue(artwork.contains("renderedArtworkOwned = true"));
        assertTrue(artwork.contains("renderedArtworkOwned = false"));
        assertTrue(artwork.contains(
                "renderedArtworkOwned || artworkBitmap == renderedArtworkBitmap"));
        assertTrue(artwork.contains("renderedArtworkBitmap = displayBitmap"));
        assertFalse(artwork.contains("if (same) return;"));

        int copyStart = source.indexOf("private static android.graphics.Bitmap "
                + "copyArtworkForDisplay(");
        int releaseStart = source.indexOf("private void releaseRenderedArtwork()", copyStart);
        String ownership = source.substring(copyStart, releaseStart);
        assertTrue(ownership.contains(
                "source.copy(android.graphics.Bitmap.Config.ARGB_8888, false)"));
        assertTrue(ownership.contains("if (source.isRecycled()) return null"));
    }

    @Test public void stableAuxiliaryValuesSkipTextProgressAndVisibilityWrites()
            throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        assertTrue(source.contains(
                "if (!TextUtils.equals(view.getText(), value)) view.setText(value)"));
        assertTrue(source.contains(
                "if (view.getVisibility() != visibility) view.setVisibility(visibility)"));
        assertTrue(source.contains(
                "if (!progress.isPressed() && progress.getProgress() != nextProgress)"));
        assertTrue(source.contains(
                "volume.getProgress() != volumePercent"));
    }

    @Test public void homePanelExposesSameGridForMoveAndFourCornerResizeEditing()
            throws IOException {
        String source = source("dezz/status/widget/launcher/media/MediaPanelView.java");
        assertTrue(source.contains("public void setInPlaceEditMode("));
        assertTrue(source.contains("grid.setGridSize(config.gridColumns, config.gridRows)"));
        assertTrue(source.contains("grid.moveToPixel(view, left, top)"));
        assertTrue(source.contains("PanelContentResizeMath.hitCorner("));
        assertTrue(source.contains("PanelContentResizeMath.resize(resizeCorner,"));
        assertTrue(source.contains("config.setPlacement(id,"));
        assertTrue(source.contains("boolean accepted = config.setPosition("));
        assertTrue(source.contains("if (accepted && editor != null)"));
        assertFalse(source.contains("private boolean resizing;"));
    }

    @Test public void settingsOpenHomeContentEditorAndOfferSynchronizedLiveEditor()
            throws IOException {
        String settings = source("dezz/status/widget/MediaPanelSettingsActivity.java");
        String launcher = source("dezz/status/widget/LauncherHomeSurface.java");
        assertTrue(settings.contains("LauncherActivity.EXTRA_EDIT_MODE"));
        assertTrue(settings.contains("LauncherActivity.EXTRA_EDIT_MEDIA_CONTENT"));
        assertTrue(settings.contains("Расположение элементов внутри блока на HOME"));
        assertTrue(settings.contains("Перетаскивайте элементы в предпросмотре"));
        assertTrue(settings.contains("settings.addView(previewHost)"));
        assertTrue(settings.contains("preview.setInPlaceEditMode(true"));
        assertTrue(launcher.contains("private void setMediaContentEditMode(boolean enabled)"));
        assertTrue(launcher.contains("mediaPanel.setInPlaceEditMode(enabled)"));
        assertTrue(launcher.contains("if (enabled && editMode) setEditMode(false)"));
    }

    @Test public void manifestExposesLeanbackCandidatesForDynamicDiscovery() throws IOException {
        String manifest = manifest();
        assertTrue(manifest.contains("android.intent.category.LAUNCHER"));
        assertTrue(manifest.contains("android.intent.category.LEANBACK_LAUNCHER"));
    }

    @Test public void loadedBroadcastHasOneShotRuntimeExpiry() throws IOException {
        String source = source("dezz/status/widget/launcher/LauncherMediaController.java");
        assertTrue(source.contains("private final Runnable broadcastExpiry"));
        assertTrue(source.contains("MediaBroadcastFreshness.expired("));
        assertTrue(source.contains("MediaBroadcastFreshness.remaining("));
        assertTrue(source.contains("scheduleBroadcastExpiry()"));
        assertTrue(source.contains("mainHandler.removeCallbacks(broadcastExpiry)"));
    }

    private static String source(String relative) throws IOException {
        Path fromRoot = Paths.get("app", "src", "main", "java").resolve(relative);
        Path fromApp = Paths.get("src", "main", "java").resolve(relative);
        Path file = Files.isRegularFile(fromRoot) ? fromRoot : fromApp;
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static String manifest() throws IOException {
        Path fromRoot = Paths.get("app", "src", "main", "AndroidManifest.xml");
        Path fromApp = Paths.get("src", "main", "AndroidManifest.xml");
        Path file = Files.isRegularFile(fromRoot) ? fromRoot : fromApp;
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static String resource(String relative) throws IOException {
        Path fromRoot = Paths.get("app", "src", "main", "res", "drawable").resolve(relative);
        Path fromApp = Paths.get("src", "main", "res", "drawable").resolve(relative);
        Path file = Files.isRegularFile(fromRoot) ? fromRoot : fromApp;
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
