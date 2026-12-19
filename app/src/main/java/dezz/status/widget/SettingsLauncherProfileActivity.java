/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;
import android.os.Bundle;
import android.content.Intent;
import dezz.status.widget.settings.SettingsAppearance;
import dezz.status.widget.settings.SettingsEditSession;
import dezz.status.widget.settings.SettingsEditorLayout;
/** Settings-only profile host; the actual HOME activity keeps its own rendering policy. */
public abstract class SettingsLauncherProfileActivity extends LauncherProfileActivity implements dezz.status.widget.settings.SettingsPreviewProvider {
    private SettingsEditSession settingsSession;
    private boolean settingsReady;
    private long pausedRevision;
    private boolean wasPaused;
    @Override protected void onCreate(Bundle state){
        SettingsAppearance.configure(this);super.onCreate(state);
        settingsSession=SettingsEditSession.begin(this,getLastCustomNonConfigurationInstance());
    }
    @Override protected void onPostCreate(Bundle state){
        super.onPostCreate(state);
        settingsReady=true;installSettings();
    }
    private void installSettings(){
        if(settingsPreview()!=null)settingsPreview().setTag(SettingsEditorLayout.PREVIEW_TAG);
        SettingsEditorLayout.install(findViewById(android.R.id.content),getClass().getName());
        if(settingsSession!=null)settingsSession.install(this,this::flushSettingsDraft,this::recreate,()->super.finish());
        SettingsAppearance.attach(this);
    }
    @Override public void onContentChanged(){super.onContentChanged();if(settingsReady)getWindow().getDecorView().post(()->{if(!isDestroyed())installSettings();});}
    protected void flushSettingsDraft() {}
    @Override public android.view.View settingsPreview(){return null;}
    @Override public Object onRetainCustomNonConfigurationInstance(){return settingsSession;}
    @Override public void finish(){
        if(settingsSession==null||!settingsSession.requestFinish(this,()->super.finish()))super.finish();
    }
    @Override public void startActivityForResult(Intent intent,int requestCode,Bundle options){
        // All driver layout routes (widgets, grid, media and navigation) use the
        // same renderer without relaunching the singleTask owner underneath us.
        // The passenger canvas is a separate display overlay with its own session.
        if (!isPassengerLauncherProfile() && intent.getComponent() != null
                && LauncherActivity.class.getName().equals(intent.getComponent().getClassName())
                && LauncherHomeSurface.requestsAnyHomeEditor(intent)) {
            intent = new Intent(intent).setClass(this, LauncherLayoutEditorActivity.class);
        }
        SettingsEditSession.carry(this,intent);super.startActivityForResult(intent,requestCode,options);
    }
    @Override protected void onDestroy(){
        if(settingsSession!=null&&!isChangingConfigurations())settingsSession.cancel(this);
        SettingsEditSession.detach(this);
        super.onDestroy();
    }
    @Override protected void onPause(){
        if(settingsSession!=null){flushSettingsDraft();pausedRevision=settingsSession.revision();wasPaused=true;}
        super.onPause();
    }
    @Override protected void onResume(){
        super.onResume();
        if(settingsSession!=null&&wasPaused&&settingsSession.revision()!=pausedRevision){
            wasPaused=false;settingsSession.invalidateOldControls();recreate();return;
        }
        wasPaused=false;
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)SettingsAppearance.apply(this,getWindow().getDecorView());}
}
