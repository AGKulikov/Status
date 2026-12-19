/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.KeyEvent;
import android.view.MotionEvent;

/** Shared host for the driver HOME task and the in-task layout editor. */
public abstract class LauncherSurfaceActivity extends LauncherProfileActivity implements LauncherHomeSurface.Host {
    private LauncherHomeSurface surface;
    @Override public boolean isPassengerLauncherProfile(){return false;}
    protected boolean acceptSurface() { return true; }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if (!acceptSurface()) { finish(); return; }
        surface=new LauncherHomeSurface(this,false);
        surface.onCreate(state);
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);if(surface!=null)surface.onNewIntent(intent);}
    @Override protected void onStart(){super.onStart();if(surface!=null)surface.onStart();}
    @Override protected void onResume(){super.onResume();if(surface!=null)surface.onResume();}
    @Override protected void onPause(){if(surface!=null)surface.onPause();super.onPause();}
    @Override protected void onStop(){if(surface!=null)surface.onStop();super.onStop();}
    @Override protected void onDestroy(){if(surface!=null)surface.onDestroy();super.onDestroy();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(surface!=null)surface.onWindowFocusChanged(focus);}
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(surface!=null && event.getActionMasked()==MotionEvent.ACTION_DOWN)
            surface.cancelAutomaticNavigatorRecovery("touch_down:source="+event.getSource());
        return super.dispatchTouchEvent(event);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if(surface!=null && NavigatorAutoLaunchPolicy.navigationKeyDown(
                event.getAction(),event.getKeyCode(),event.getRepeatCount()))
            surface.cancelAutomaticNavigatorRecovery("navigation_key_down:code="+event.getKeyCode()
                    +", source="+event.getSource());
        return super.dispatchKeyEvent(event);
    }
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(surface!=null)surface.onTrimMemory(level);}
    @Override public void onBackPressed(){if(surface==null)super.onBackPressed();else surface.onBackPressed();}
    @Override public Object onRetainCustomNonConfigurationInstance(){return surface==null?null:surface.onRetainCustomNonConfigurationInstance();}
    @Override public Context context(){return this;}
    @Override public Window window(){return getWindow();}
    @Override public WindowManager windowManager(){return getWindowManager();}
    @Override public Intent intent(){return getIntent();}
    @Override public void intent(Intent intent){setIntent(intent);}
    @Override public void content(View view){setContentView(view);}
    @Override public void feature(int feature){requestWindowFeature(feature);}
    @Override public boolean overlay(){return false;}
    @Override public boolean finishing(){return isFinishing();}
    @Override public boolean destroyed(){return isDestroyed();}
    @Override public boolean changingConfiguration(){return isChangingConfigurations();}
    @Override public boolean taskRoot(){return isTaskRoot();}
    @Override public Object retained(){return getLastCustomNonConfigurationInstance();}
    @Override public void back(){super.onBackPressed();}
    @Override public void launchedExternal(){}
    @Override public void launch(Intent intent,int requestCode,Bundle options){super.startActivityForResult(intent,requestCode,options);}
}
