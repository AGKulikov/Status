// Requests use synthetic addresses and a fresh GATT client. No real BLE or HCI.
// The input selects the ATT channel snapshot and, only for pending opens,
// a simulated lower-layer result. No ANCS subscription is inferred here.
#include <cassert>
#include <cstdint>
#include <cstdlib>
#include <iostream>
#include <set>
#include <sstream>
#include <string>

#include "link.inc"
#undef LOG
#undef VLOG
namespace timer {
#include "alarm.inc"

int expire(int peer) {
    static_assert(L2CAP_BLE_LINK_CONNECT_TIMEOUT_MS == 30000);
    link_data = {};
    link_data.link_state = LST_CONNECTING;
    l2cb = {true, peer};
    mode = PENDING;
    cancels = released_reason = 0;
    l2c_link_timeout(&link_data);
    assert(cancels == 1 && released_reason == L2CAP_CONN_CANCEL && mode == BLE_CONN_CANCEL);
    return released_reason;
}
}  // namespace timer

using timer::StringPrintf;
using timer::BTIF_DEBUG_CONNECTED;
using timer::BTIF_DEBUG_DISCONNECTED;
using timer::GATT_CONN_UNKNOWN;
using tGATT_DISCONN_REASON = int;
enum { BTA_GATTC_SERV_IDLE, BTA_GATTC_SERV_LOAD, BTA_GATTC_SERV_DISC };
constexpr int BTA_TRANSPORT_BR_EDR = 1, BTA_ID_GATTC = 0, BTA_ALL_APP_ID = 0;
constexpr int peer = 22;
constexpr tGATT_IF client_if = 12;
struct Header { uint16_t event = 0, layer_specific = 0; };
struct tBTA_GATTC_DATA {
    struct {
        Header hdr;
        int role, client_if, reason, transport, remote_bda;
    } int_conn{};
    Header& hdr = int_conn.hdr;
    struct {
        int remote_bda = peer, transport = BT_TRANSPORT_LE;
        bool opportunistic = false;
        uint8_t initiating_phys = 1;
    } api_conn;
} message;
struct Registration { int client_if; };
struct Server {
    bool connected = false, srvc_hdl_chg = false;
    int mtu = 0, state = BTA_GATTC_SERV_IDLE;
    std::set<int> srvc_cache{1};  // Fixture only. No service discovery or CCCD here.
};
struct tBTA_GATTC_CLCB {
    Registration* p_rcb;
    Server* p_srcb;
    int bda = peer, transport = BT_TRANSPORT_LE, state = 0;
    uint16_t bta_conn_id = 0;
    tBTA_GATTC_DATA* p_q_cmd = nullptr;
};

int open_status, deallocated;
void bta_gattc_send_open_cback(Registration* r, int status, int address, int, int tr, int) {
    assert(r->client_if == client_if && address == peer && tr == BT_TRANSPORT_LE);
    assert(open_status == -1);
    open_status = status;
}
void bta_gattc_clcb_dealloc(tBTA_GATTC_CLCB*) { ++deallocated; }
void GATT_GetConnectionInfor(uint16_t id, tGATT_IF* app, RawAddress& addr, tBT_TRANSPORT* tr) {
    auto* t = gatt_find_tcb_by_addr(peer, BT_TRANSPORT_LE);
    assert(t && id == GATT_CREATE_CONN_ID(t->tcb_idx, client_if));
    *app = client_if;
    addr = peer;
    *tr = BT_TRANSPORT_LE;
}
bool bta_gattc_cache_load(tBTA_GATTC_CLCB*) { std::abort(); }
void bta_gattc_reset_discover_st(Server*, int) { std::abort(); }
void bta_sys_conn_open(int, int, int) { std::abort(); }
int loghex(int n) { return n; }
void btif_debug_conn_state(...) {}
int L2CA_GetBleConnRole(int) { return 0; }
void* osi_calloc(size_t n) {
    assert(n == sizeof(message));
    message.int_conn = {};
    return &message;
}
void bta_sys_sendmsg(tBTA_GATTC_DATA* msg) { assert(msg == &message); }
bool bta_gattc_sm_execute(tBTA_GATTC_CLCB*, uint16_t, tBTA_GATTC_DATA*);
#include "bta.inc"

void run(const std::string& state, const std::string& outcome) {
    // Fresh tables on every request. Prior client 11 may still hold this peer.
    starts = allocations = deallocated = 0;
    open_status = -1;
    link1 = {};
    link2 = {};
    link2.address = -1;
    if (state == "absent") link1.address = -1;
    else if (state == "closing") link1.state = GATT_CH_CLOSING;
    else if (state == "connecting") link1.state = GATT_CH_CONN;
    else link1.state = GATT_CH_OPEN;
    if (state == "held" || state == "connecting") link1.app_hold_link.insert(11);

    Registration app{client_if};
    Server cache;
    tBTA_GATTC_CLCB client{&app, &cache};
    tBTA_GATTC_DATA request;
    client.state = BTA_GATTC_IDLE_ST;
    bta_gattc_sm_execute(&client, BTA_GATTC_API_OPEN_EVT, &request);

    auto* t = gatt_find_tcb_by_addr(peer, BT_TRANSPORT_LE);
    assert(t);
    const bool accepted = t->app_hold_link.count(client_if) != 0;
    const bool immediate = client.bta_conn_id != 0;
    if (open_status == -1) {
        assert(client.state == BTA_GATTC_W4_CONN_ST && accepted && !immediate);
        // Fixed-channel delivery is a test boundary. Dispatch real Pie events synchronously.
        const bool ok = outcome == "success";
        int reason = ok ? 0 : (outcome == "timeout" ? timer::expire(peer) : 8);
        uint16_t id = 0;
        if (ok) {
            gatt_set_ch_state(t, GATT_CH_OPEN);
            bool connected = GATT_GetConnIdIfConnected(client_if, peer, &id, BT_TRANSPORT_LE);
            assert(connected);
        }
        bta_gattc_conn_cback(client_if, peer, id, ok, reason, BT_TRANSPORT_LE);
        bta_gattc_sm_execute(&client, message.hdr.event, &message);
    }

    assert(accepted == (state != "closing"));
    assert(starts == int(state == "released" || state == "absent"));
    assert(immediate == (state == "held" || state == "released"));
    assert(open_status == (immediate || (accepted && outcome == "success") ? 0 : 133));
    assert(deallocated == int(open_status != 0));
    std::cout << accepted << ' ' << starts << ' ' << immediate << ' ' << open_status << std::endl;
}

int main() {
    std::string line, state, outcome, extra;
    while (std::getline(std::cin, line)) {
        std::istringstream input(line);
        if (!(input >> state >> outcome) || input >> extra ||
            (state != "held" && state != "released" && state != "closing" &&
             state != "connecting" && state != "absent") ||
            (outcome != "success" && outcome != "timeout" && outcome != "failure")) {
            std::cerr << "Expected ATT state and outcome" << std::endl;
            return 2;
        }
        run(state, outcome);
    }
    return std::cin.bad() ? 1 : 0;
}
