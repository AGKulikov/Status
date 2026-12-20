// SPDX-License-Identifier: GPL-3.0-or-later
package ecarx.car.hardware.vehicle;

import ecarx.car.hardware.annotation.ApiResult;
import java.util.ArrayList;
import java.util.List;

/** Request status and read-back are independent values, neither proves visible output. */
public final class ECarXCarProfiletransferManager {
    public final List<Integer> requests = new ArrayList<>();
    public ApiResult status = ApiResult.SUCCEED;
    public int reply = -1;
    public boolean offline;

    public ApiResult CB_HudDispModSetgReq(int mode) {
        requests.add(mode);
        if (offline) throw new IllegalStateException("fixture offline");
        return status;
    }

    public PATypes.PA_HudDispModSetgReq getPA_HudDispModSetgReq() {
        return new PATypes.PA_HudDispModSetgReq(reply);
    }
}
