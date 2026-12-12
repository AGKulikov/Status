// Symbolic host-layer probe. No actual addresses, keys, Bluetooth hardware or radios.
#include <bitset>
#include <cassert>
#include <cstdint>
#include <iostream>
#include <limits>
#include <string>

enum Label { empty, requested, identity, current };
struct RawAddress {
    Label value = empty;
    bool IsEmpty() const { return value == empty; }
};
struct tBTM_SEC_DEV_REC {
    struct {
        unsigned in_controller_list;
        uint8_t static_addr_type;
        RawAddress static_addr, cur_rand_addr;
    } ble;
    struct { int min_conn_int, max_conn_int, slave_latency, supervision_tout; } conn_params;
} record;
struct tBTM_BLE_CB { int scan_int, scan_win, privacy_mode; };
struct { tBTM_BLE_CB ble_ctr_cb; } btm_cb;
struct tL2C_LCB {
    RawAddress remote_bd_addr;
    uint8_t ble_addr_type, initiating_phys;
    int link_state, l2c_lcb_timer;
};
struct { bool is_ble_connecting; RawAddress ble_connecting_bda; } l2cb;
struct Controller {
    bool privacy, extended;
    bool supports_ble_privacy() const { return privacy; }
    bool supports_ble_extended_advertising() const { return extended; }
} controller;
struct EXT_CONN_PHY_CFG {
    int scan_int, scan_win, conn_int_min, conn_int_max, conn_latency, sup_timeout,
        min_ce_len, max_ce_len;
};
// Unrelated scan and connection parameter placeholders, never used for radio I/O.
enum { BTM_BLE_SCAN_PARAM_UNDEF = -1, BTM_BLE_SCAN_FAST_INT, BTM_BLE_SCAN_FAST_WIN,
       BTM_BLE_STATE_INIT, BTM_BLE_CONN_PARAM_UNDEF, BTM_BLE_CONN_INT_MIN_DEF,
       BTM_BLE_CONN_INT_MAX_DEF, BTM_BLE_CONN_SLAVE_LATENCY_DEF, BTM_BLE_CONN_TIMEOUT_DEF,
       LST_CONNECTING, BLE_DIR_CONN };
#define LOG_ASSERT(cond) if (!(cond)) std::cerr
#define L2CAP_TRACE_ERROR(...) ((void)0)
#define L2CAP_TRACE_WARNING(...) ((void)0)

struct {
    int sent, resolution, peer_type, timer_ms;
    bool extended;
    Label label;
} observed;
Controller* controller_get_interface() { return &controller; }
tBTM_SEC_DEV_REC* btm_find_dev(RawAddress a) { return a.value == requested ? &record : nullptr; }
tBTM_SEC_DEV_REC* btm_find_or_alloc_dev(RawAddress a) { return btm_find_dev(a); }
void btm_ble_enable_resolving_list(int) { observed.resolution = 1; }
void btm_ble_disable_resolving_list(int, bool) { observed.resolution = -1; }
bool btm_ble_topology_check(int) { return true; }
void l2cu_release_lcb(tL2C_LCB*) {}
void btm_ble_set_conn_st(int) {}
void l2c_lcb_timer_timeout(void*) {}
void alarm_set_on_mloop(int, int ms, void (*)(void*), tL2C_LCB*) { observed.timer_ms = ms; }
void send(bool ext, int filter, int type, RawAddress a) {
    assert(filter == 0);
    ++observed.sent;
    observed.extended = ext;
    observed.peer_type = type;
    observed.label = a.value;
}
void btsnd_hcic_ble_ext_create_conn(int filter, int, int type, RawAddress a, int, EXT_CONN_PHY_CFG*) {
    send(true, filter, type, a);
}
void btsnd_hcic_ble_create_ll_conn(int, int, int filter, int type, RawAddress a,
                                  int, int, int, int, int, int, int) {
    send(false, filter, type, a);
}

#include <pie.inc>

int main() {
    struct Case {
        const char* name;
        unsigned flags;
        bool have_current, privacy, extended;
        uint8_t input_type, static_type;
        Label expected;
        int expected_type, resolution_request;
    };
    constexpr unsigned rl = BTM_RESOLVING_LIST_BIT;
    const Case cases[] = {
        {"public_no_entry", 0, false, true, false, 0, 0, requested, 0, -1},
        {"allow_list_only", BTM_WHITE_LIST_BIT, false, true, false, 0, 0, requested, 0, -1},
        {"current_rpa_input_public", 0, true, true, false, 0, 0, current, 0, -1},
        {"current_rpa_input_random", 0, true, true, false, 1, 0, current, 1, -1},
        {"listed_public", rl, false, true, false, 0, 0, identity, 2, 1},
        {"listed_public_and_current", rl, true, true, false, 1, 0, identity, 2, 1},
        {"listed_static_random", rl, false, true, false, 1, 1, identity, 3, 1},
        {"listed_without_controller_privacy", rl, false, false, false, 0, 0, identity, 0, 1},
        {"listed_extended", rl, false, true, true, 0, 0, identity, 0, 1},
        {"listed_random_extended", rl, false, true, true, 0, 1, identity, 1, 1},
    };
    const char* labels[] = {"empty", "requested", "identity", "current"};
    for (const auto& c : cases) {
        controller = {c.privacy, c.extended};
        record = {};
        record.ble = {c.flags, c.static_type, {identity}, {c.have_current ? current : empty}};
        tL2C_LCB link{{requested}, c.input_type, 1, 0, 0};
        observed = {};
        l2cb = {};
        bool launched = l2cble_init_direct_conn(&link);
        assert(launched && observed.sent == 1 && observed.extended == c.extended);
        assert(observed.label == c.expected && observed.peer_type == c.expected_type);
        assert(observed.resolution == c.resolution_request && observed.timer_ms == 30000);
        assert(l2cb.is_ble_connecting && l2cb.ble_connecting_bda.value == requested);
        std::cout << c.name << " create=" << (observed.extended ? "extended" : "legacy")
                  << " peer=" << labels[observed.label] << " type=" << observed.peer_type
                  << " resolution_request=" << (observed.resolution > 0 ? "on" : "off")
                  << " timer_ms=" << observed.timer_ms << '\n';
    }
}
