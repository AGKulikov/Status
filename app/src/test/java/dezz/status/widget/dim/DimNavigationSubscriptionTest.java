/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.dim;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class DimNavigationSubscriptionTest {
    public interface Callback {
        void onDoInteractionAction(int action, Object address);
        void onSearchAddress(String query);
    }

    public static final class Vendor {
        Callback slot;
        int removals;
        boolean fail;
        public void registerNavigationInteractionCallback(Callback value){
            slot=value;
            if(fail)throw new IllegalStateException("registration interrupted");
        }
        public void unregisterNavigationInteractionCallback(Callback ignored){
            removals++;
            slot=null; // AdaptAPI clears the slot regardless of which callback was passed.
        }
    }

    @Test public void oldCloseCannotEraseNewCallbackAndRetiredProxiesAreSilent() throws Exception {
        Vendor vendor=new Vendor();
        List<Integer> actions=new ArrayList<>();
        DimNavigationSubscription old=DimNavigationSubscription.open(vendor,Callback.class,actions::add);
        Callback retired=vendor.slot;
        retired.onDoInteractionAction(35,new Object());
        try(DimNavigationSubscription current=DimNavigationSubscription.open(vendor,Callback.class,actions::add)){
            Callback live=vendor.slot;
            old.close();old.close();
            assertSame(live,vendor.slot);
            assertEquals(0,vendor.removals);
            retired.onDoInteractionAction(33,null);
            live.onSearchAddress("ignored");
            live.onDoInteractionAction(34,null);
            live.onDoInteractionAction(33,null);
            live.onDoInteractionAction(36,null);
            live.onDoInteractionAction(35,null);
            current.close();
            live.onDoInteractionAction(33,null);
        }
        assertEquals(Arrays.asList(35,33,36,35),actions);
        assertEquals(1,vendor.removals);
        assertNull(vendor.slot);
    }

    @Test public void registrationThatFailsAfterAssigningSlotDoesNotLeaveListener() throws Exception {
        Vendor vendor=new Vendor();
        vendor.fail=true;
        assertThrows(ReflectiveOperationException.class,
                ()->DimNavigationSubscription.open(vendor,Callback.class,action->fail()));
        assertNull(vendor.slot);
        vendor.fail=false;
        try(DimNavigationSubscription current=DimNavigationSubscription.open(vendor,Callback.class,action->fail())){
            assertNotNull(vendor.slot);
        }
        assertNull(vendor.slot);
    }
}
