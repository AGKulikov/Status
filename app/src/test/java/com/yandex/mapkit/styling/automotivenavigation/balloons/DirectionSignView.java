/* Test-only model of the class name and public getItems() method. No MapKit code. */
package com.yandex.mapkit.styling.automotivenavigation.balloons;

import android.content.Context;
import android.widget.LinearLayout;
import java.util.Collections;
import java.util.List;

public final class DirectionSignView extends LinearLayout {
    public DirectionSignView(Context context) { super(context); }
    public List<Integer> getItems() { return Collections.nCopies(getChildCount(), 1); }
}
