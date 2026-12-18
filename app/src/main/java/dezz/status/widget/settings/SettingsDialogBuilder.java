/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.view.Window;
import androidx.appcompat.app.AlertDialog;

/** The same form navigation and typography inside nested editor windows. */
public final class SettingsDialogBuilder extends AlertDialog.Builder {
    private CharSequence title = "";
    private View content;
    private boolean editorSections = true;
    /** Lists are one form, not a set of automatically inferred editor sections. */
    public SettingsDialogBuilder plainContent() { editorSections = false; return this; }
    private static final java.util.Map<DialogInterface,SettingsEditSession.Savepoint> checkpoints=new java.util.WeakHashMap<>();
    public SettingsDialogBuilder(Context context) { super(context); }
    private View preview(){
        Context context=getContext();
        while(context instanceof android.content.ContextWrapper){
            if(context instanceof SettingsPreviewProvider)return ((SettingsPreviewProvider)context).settingsPreview();
            Context next=((android.content.ContextWrapper)context).getBaseContext();if(next==context)break;context=next;
        }
        return null;
    }
    @Override public SettingsDialogBuilder setTitle(CharSequence title) {
        this.title = title; super.setTitle(title); return this;
    }
    @Override public SettingsDialogBuilder setTitle(int title) { return setTitle(getContext().getText(title)); }
    @Override public SettingsDialogBuilder setView(View view) { content = view; return this; }
    @Override public SettingsDialogBuilder setPositiveButton(CharSequence text,DialogInterface.OnClickListener listener){
        super.setPositiveButton(text,(dialog,which)->{if(listener!=null)listener.onClick(dialog,which);accept(dialog);});return this;
    }
    @Override public SettingsDialogBuilder setPositiveButton(int text,DialogInterface.OnClickListener listener){return setPositiveButton(getContext().getText(text),listener);}
    @Override public SettingsDialogBuilder setItems(CharSequence[] items,DialogInterface.OnClickListener listener){
        super.setItems(items,(dialog,which)->{if(listener!=null)listener.onClick(dialog,which);accept(dialog);});return this;
    }
    public static void accept(DialogInterface dialog){SettingsEditSession.Savepoint checkpoint=checkpoints.get(dialog);if(checkpoint!=null)checkpoint.accept();}
    public static void commitAndDismiss(DialogInterface dialog){accept(dialog);dialog.dismiss();}
    /** Style plain callbacks (colour/number pickers) without adding a second savepoint. */
    public static void styleDialog(AlertDialog dialog) { style(dialog); }
    static void style(AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) return;
        Context context = dialog.getContext();
        window.setBackgroundDrawable(new InsetDrawable(
                SettingsStyle.rounded(context, SettingsStyle.surface(context), 20),
                SettingsStyle.dp(context, 8)));
        window.getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                SettingsAppearance.observe(context, view);
            }
            @Override public void onViewDetachedFromWindow(View view) {}
        });
    }

    @Override public AlertDialog create() {
        if (content != null) {
            if(content instanceof android.widget.LinearLayout
                    &&((android.widget.LinearLayout)content).getOrientation()==android.widget.LinearLayout.VERTICAL
                    &&((android.widget.LinearLayout)content).getChildCount()>=4){
                android.widget.ScrollView scroll=new android.widget.ScrollView(getContext());scroll.addView(content);content=scroll;
            }
            View preview=editorSections?preview():null;
            if(preview!=null&&(content instanceof android.widget.ScrollView||content instanceof androidx.core.widget.NestedScrollView)){
                android.view.ViewGroup scroller=(android.view.ViewGroup)content;
                if(scroller.getChildCount()==1&&scroller.getChildAt(0) instanceof android.widget.LinearLayout){
                    android.widget.LinearLayout form=(android.widget.LinearLayout)scroller.getChildAt(0);
                    if(form.getChildCount()>=4)form.addView(new SettingsPreviewView(getContext(),preview));
                }
            }
            View wrapped = editorSections ? SettingsEditorLayout.wrap(getContext(), content,
                    getContext().getClass().getName() + ":" + title) : content;
            if (editorSections && wrapped == content) SettingsEditorLayout.install(content, getContext().getClass().getName() + ":" + title);
            // Reserve room for the title, explanation and confirmation buttons. A minimum
            // form height can push the only accepting button below the visible dialog.
            android.widget.FrameLayout bounded = new android.widget.FrameLayout(getContext()) {
                @Override protected void onMeasure(int width, int height) {
                    int screen = getResources().getDisplayMetrics().heightPixels;
                    int reserve = Math.round(240 * getResources().getDisplayMetrics().density);
                    int cap = Math.max(screen / 4, screen - reserve);
                    if (View.MeasureSpec.getMode(height) != View.MeasureSpec.UNSPECIFIED)
                        cap = Math.min(cap, View.MeasureSpec.getSize(height));
                    super.onMeasure(width, View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST));
                }
            };
            bounded.addView(wrapped, new android.widget.FrameLayout.LayoutParams(-1,
                    wrapped instanceof SettingsEditorLayout ? -1 : -2));
            super.setView(bounded);
        }
        AlertDialog dialog = SettingsWindowOwner.attach(getContext(),super.create());
        style(dialog);
        SettingsEditSession session=SettingsEditSession.find(getContext());
        if(session!=null){
            SettingsEditSession.Savepoint checkpoint=session.checkpoint();checkpoints.put(dialog,checkpoint);
            dialog.getWindow().getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View view){}
                @Override public void onViewDetachedFromWindow(View view){checkpoint.finish();checkpoints.remove(dialog);}
            });
        }
        // List-only forms (for example, button colours) also receive a nested search focus.
        dialog.getWindow().getDecorView().post(() -> {
            if (dialog.isShowing()) SettingsSearchNavigator.focusDialog(getContext(), dialog);
        });
        return dialog;
    }
}
