/* SPDX-License-Identifier: GPL-3.0-or-later */
/* Optional isolated APK test. Follow FactoryTurnRendererProbe.java, compile RouteBalloonFactory and ReflectMethods and run this test class instead. */
package ru.natro.navigation;

import static org.junit.Assert.*;
import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.yandex.mapkit.directions.driving.*;
import java.util.*;
import local.bench.IsolatedRunner;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;

@RunWith(IsolatedRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=28, manifest=Config.NONE, application=Application.class, qualifiers="ru-rRU-mdpi")
public class RouteBalloonFactoryTest {
    private Context context;
    private RouteBalloonFactory factory;
    @Before public void setup() {
        context = RuntimeEnvironment.getApplication();
        androidx.constraintlayout.widget.R.resources = context.getResources();
        factory = new RouteBalloonFactory();
    }

    private static Lane lane(LaneDirection direction, boolean active) {
        return new Lane() {
            @Override public LaneKind getLaneKind(){ return LaneKind.PLAIN_LANE; }
            @Override public List<LaneDirection> getDirections(){ return List.of(direction); }
            @Override public LaneDirection getHighlightedDirection(){ return active ? direction : null; }
        };
    }

    private static LaneSign threeLanes(int activeIndex) {
        return new LaneSign() {
            @Override public List<Lane> getLanes() {
                return List.of(lane(LaneDirection.LEFT90, activeIndex==0),
                        lane(LaneDirection.STRAIGHT_AHEAD, activeIndex==1),
                        lane(LaneDirection.RIGHT90, activeIndex==2));
            }
            @Override public Boolean getAnnotated(){ return true; }
        };
    }

    private String verifyDrawable(String key, String name) throws Exception {
        assertNotNull(key, name);
        assertFalse(key, name.isEmpty());
        int id=context.getResources().getIdentifier(name,"drawable",context.getPackageName());
        assertTrue(key + " " + name, id != 0);
        var drawable = context.getDrawable(id);
        assertNotNull(key,drawable);
        int width=drawable.getIntrinsicWidth(), height=drawable.getIntrinsicHeight();
        assertTrue(key,width>0 && height>0);
        Bitmap b = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        drawable.setBounds(0,0,width,height);
        drawable.draw(new Canvas(b));
        int n=0;
        for(int y=0;y<height;y++)
            for(int x=0;x<width;x++) if((b.getPixel(x,y)>>>24)>0)n++;
        assertTrue(key,n>0);
        System.out.printf(Locale.ROOT,"image %s %dx%d visible=%d %s%n", key,width,height,n,name);
        b.recycle();
        return name;
    }

    @Test public void ordinaryAndRoundabout() throws Exception {
        Map<String,String> names=new LinkedHashMap<>();
        for(Action value : Action.values()) {
            String action = value.name();
            String image=factory.image(context, action);
            assertEquals(action,image,factory.image(context,action));
            if(value==Action.WAYPOINT){
                assertEquals(action,"",image);
                System.out.println("image WAYPOINT no glyph");
                continue;
            }
            names.put(action, verifyDrawable(action,image));
        }
        String p="mapkit_styling_automotive_context_ra_";
        assertEquals(p+"turn_right",names.get("RIGHT"));
        assertEquals(p+"turn_left",names.get("LEFT"));
        assertEquals(p+"forward",names.get("STRAIGHT"));
        assertEquals(p+"in_circular_movement",names.get("ENTER_ROUNDABOUT"));
        assertEquals(p+"out_circular_movement",names.get("LEAVE_ROUNDABOUT"));
    }

    @Test public void lanes() throws Exception {
        assertEquals(0, factory.lanes(context,null).length());
        for(int selected=2;selected>=0;selected--) {
            JSONArray lanes=factory.lanes(context,threeLanes(selected));
            assertEquals(3,lanes.length());
            for(int i=0;i<lanes.length();i++){
                JSONObject row=lanes.getJSONObject(i);
                System.out.println("lane "+selected+" "+i+" "+row);
                assertEquals(36,row.getInt("width"));
                assertEquals(40,row.getInt("height"));
                assertEquals(i==0?8:-16,row.getInt("left"));
                assertEquals(i==2?8:0,row.getInt("right"));
                String direction=List.of("left90","straightahead","right90").get(i);
                String resource="mapkit_styling_automotive_context_lane_"+direction+"_large";
                assertEquals(resource,row.getJSONArray("secondary").getString(0));
                assertEquals(i==selected?resource:"",row.getString("highlighted"));
                if (i==selected) verifyDrawable("highlighted-"+i,row.getString("highlighted"));
                JSONArray secondary = row.getJSONArray("secondary");
                if(i!=selected) assertTrue(secondary.length()>0);
                for(int j=0;j<secondary.length();j++) verifyDrawable("secondary-"+i,secondary.getString(j));
            }
        }
    }
}
