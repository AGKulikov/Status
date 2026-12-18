package dezz.status.widget.servicemode;
import android.content.Context;
import java.io.IOException;
/** Android process handoff double, self journal and package changes run the production code. */
final class ServiceModeRuntime {
    static boolean hidden, failWake, busy, failDrain;
    static java.io.Closeable lock(Context c) throws IOException {
        if(busy)throw new IOException("maintenance busy");
        busy=true;
        return ()->busy=false;
    }
    static void transition(Context c,boolean suspend) throws IOException {
        if(!busy||!NatroSelfVisibility.recorded(c))throw new AssertionError("journal retired before shutdown");
        if (!suspend && failDrain)throw new IOException("drain refused");
        hidden=true;
    }
    static void resume(Context c) throws IOException {
        if(busy||NatroSelfVisibility.recorded(c))throw new AssertionError("wake before release");
        if (failWake)throw new IOException("wake refused");
        hidden=false;
    }
}
