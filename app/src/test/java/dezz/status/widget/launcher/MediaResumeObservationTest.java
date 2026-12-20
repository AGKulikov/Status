package dezz.status.widget.launcher;

import android.app.Application;
import android.content.SharedPreferences;
import org.robolectric.RuntimeEnvironment;
import android.media.session.PlaybackState;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class MediaResumeObservationTest {
    @Test public void preparationAndPollingCannotMoveActualPlayTimestamps() {
        SharedPreferences plan = RuntimeEnvironment.getApplication()
                .getSharedPreferences("command-timing", Application.MODE_PRIVATE);
        for (MediaResumeCommand.Result result : MediaResumeCommand.Result.values()) {
            if (result == MediaResumeCommand.Result.SESSION_COMMAND
                    || result == MediaResumeCommand.Result.RECEIVER_COMMAND) continue;
            SharedPreferences.Editor editor = plan.edit();
            MediaAutoResumeController.recordPlayReturn(plan, editor, result, 1000);
            editor.apply();
            assertTrue(plan.getAll().isEmpty());
        }
        for (MediaResumeCommand.Result result : new MediaResumeCommand.Result[]{
                MediaResumeCommand.Result.SESSION_COMMAND, MediaResumeCommand.Result.RECEIVER_COMMAND}) {
            plan.edit().clear().apply();
            SharedPreferences.Editor first = plan.edit();
            MediaAutoResumeController.recordPlayReturn(plan, first, result, 3000);
            first.apply();
            SharedPreferences.Editor poll = plan.edit();
            MediaAutoResumeController.recordPlayReturn(plan, poll,
                    MediaResumeCommand.Result.WAITING_FOR_SESSION, 5000);
            poll.apply();
            assertEquals(3000L, plan.getLong("firstCommandElapsed", -1));
            assertEquals(3000L, plan.getLong("lastCommandElapsed", -1));
        }
    }
    @Test public void roadSequenceWaitsForNoneAndBufferingThenConfirmsPlaying() {
        int[] states={PlaybackState.STATE_NONE, PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_PLAYING};
        for (int state : states) {
            PlaybackState snapshot=new PlaybackState.Builder().setState(state,1200,1f,12345).build();
            MediaResumeCommand.DispatchTrace trace=MediaResumeCommand.observePlaybackState(snapshot);
            assertEquals(state==PlaybackState.STATE_PLAYING
                    ? MediaResumeCommand.Result.ALREADY_PLAYING
                    : MediaResumeCommand.Result.WAITING_FOR_SESSION, trace.result);
            assertTrue(trace.detail.contains("route=observe_only"));
            assertTrue(trace.detail.contains("wave_mode=unknown"));
        }
    }
    @Test public void missingSessionOrErrorDoesNotAuthorizeFallback() {
        assertEquals(MediaResumeCommand.Result.WAITING_FOR_SESSION,
                MediaResumeCommand.observePlaybackState(null).result);
        for(int state:new int[]{PlaybackState.STATE_ERROR,PlaybackState.STATE_PAUSED,
                PlaybackState.STATE_STOPPED,PlaybackState.STATE_CONNECTING})
            assertEquals(MediaResumeCommand.Result.WAITING_FOR_SESSION,
                    MediaResumeCommand.observePlaybackState(new PlaybackState.Builder()
                            .setState(state,0,0).build()).result);
    }
}
