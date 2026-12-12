// Unit boundary. No radio, key material, phone or Binder transport.
// Use Pie functions for timeout, cancellation, connection event, dispatch and open failure.
// The intervening fixed-channel disconnect and message delivery are simulated explicitly.
#include <cstdint>
#include <cstdlib>
#include <cassert>
#include <iostream>
#include <sstream>
using RawAddress = int; // symbolic peers
struct tL2C_CCB { tL2C_CCB *p_next_ccb; };
using tL2CA_ECHO_RSP_CB = void(int);
using tBTM_STATUS = int;
using period_ms_t = int;
struct tL2C_LCB {
    int link_role{}, link_state{}, disc_reason{}, handle{}, l2c_lcb_timer{};
    bool is_bonding{};
    struct { tL2C_CCB *p_first_ccb{}; } ccb_queue;
    tL2C_CCB *p_pending_ccb{};
    tL2CA_ECHO_RSP_CB *p_echo_rsp_cb{};
} link_data;
struct { bool is_ble_connecting; RawAddress ble_connecting_bda; } l2cb;
enum { BLE_CONN_IDLE, BLE_CONN_CANCEL, PENDING, HCI_ROLE_SLAVE, BT_TRANSPORT_LE,
       LST_CONNECTING_WAIT_SWITCH, LST_CONNECTING, LST_CONNECT_HOLDING, LST_DISCONNECTING,
       LST_CONNECTED, L2CEVT_LP_DISCONNECT_IND, L2CAP_PING_RESULT_NO_RESP, HCI_ERR_PEER_USER,
       BTM_CMD_STORED, BTM_CMD_STARTED, BTM_SUCCESS, BTM_BUSY, L2CAP_LINK_DISCONNECT_TIMEOUT_MS,
       BT_1SEC_TIMEOUT_MS, BTIF_DEBUG_CONNECTED, BTIF_DEBUG_DISCONNECTED, GATT_CONN_UNKNOWN };
int mode, cancels, released_reason, open_status, close_action, deallocated;
#define L2CAP_TRACE_WARNING(...) ((void)0)
#define L2CAP_TRACE_EVENT(...) ((void)0)
#define LOG(...) std::ostringstream()
#define VLOG(...) std::ostringstream()
template<class... Ts> int StringPrintf(const char*, Ts...) {return 0;}
#define UNUSED_ATTR [[maybe_unused]]
#define BTA_GATT_DEBUG 0
#define TRUE 1
#define BTA_SYS_EVT_START(id) 0x100
int btm_ble_get_conn_st(){return mode;}
void btm_ble_set_conn_st(int s){mode=s;}
void btsnd_hcic_ble_create_conn_cancel(){++cancels;}
void btm_ble_dequeue_direct_conn_req(int){}
void *btm_bda_to_acl(int,int){return nullptr;}
tL2C_LCB *l2cu_find_lcb_by_bd_addr(int,int){return &link_data;}
void l2cu_release_lcb(tL2C_LCB *l){if (!released_reason) released_reason=l->disc_reason;}
void l2c_csm_execute(...){std::abort();}
void l2c_link_check_send_pkts(...){std::abort();}
int btm_sec_disconnect(...){std::abort();}
void btsnd_hcic_disconnect(...){std::abort();}
void l2cu_process_fixed_disc_cback(...){std::abort();}
void alarm_set_on_mloop(...){std::abort();}
void l2c_lcb_timer_timeout(){}
using tGATT_IF=int;
using tGATT_DISCONN_REASON=int;
using tBT_TRANSPORT=int;
struct tBTA_GATTC_DATA {
    struct {
        struct {uint16_t event, layer_specific;} hdr;
        int role, client_if, reason, transport, remote_bda;
    } int_conn;
} message;
struct tBTA_GATTC_CLCB {
    int p_rcb{}, bda{}, bta_conn_id{}, transport{}, state{};
    tBTA_GATTC_DATA *p_q_cmd{};
} client;
int loghex(int n){return n;}
void btif_debug_conn_state(...){}
int L2CA_GetBleConnRole(int){return 0;}
void *osi_calloc(size_t n){assert(n==sizeof(message));message={};return &message;}
void bta_sys_sendmsg(tBTA_GATTC_DATA* msg){assert(msg==&message);}
void bta_gattc_send_open_cback(int,int status,int,int,int,int){open_status=status;}
void bta_gattc_clcb_dealloc(tBTA_GATTC_CLCB*){++deallocated;}
void bta_gattc_close(tBTA_GATTC_CLCB*, tBTA_GATTC_DATA*){++close_action;}
#include "failure.inc"

void reset(int state) {
    link_data={}; link_data.link_state=LST_CONNECTING; l2cb={true,42}; mode=PENDING;
    client={}; client.state=state; open_status=-1; close_action=cancels=released_reason=deallocated=0;
}
void inject_disconnect(int reason) {
    bta_gattc_conn_cback(1,42,1,false,reason,BT_TRANSPORT_LE);
    assert(message.int_conn.reason==reason && message.int_conn.hdr.event==BTA_GATTC_INT_DISCONN_EVT);
    bta_gattc_sm_execute(&client,message.int_conn.hdr.event,&message);
}
int main() {
    reset(BTA_GATTC_W4_CONN_ST);
    assert(L2CAP_BLE_LINK_CONNECT_TIMEOUT_MS==30000);
    l2c_link_timeout(&link_data); // explicitly fire the alarm, no wall clock
    assert(cancels==1 && released_reason==L2CAP_CONN_CANCEL && mode==BLE_CONN_CANCEL);
    inject_disconnect(released_reason);
    assert(open_status==133 && deallocated==1 && !close_action);
    std::cout<<"timeout cancel_count="<<cancels<<" release_reason="<<released_reason
             <<" injected_disconnect=w4_conn open_status="<<open_status<<"\n";
    for (int reason: {8,19,40}) {
        reset(BTA_GATTC_W4_CONN_ST); inject_disconnect(reason);
        assert(open_status==133 && deallocated==1 && !cancels);
        std::cout<<"w4_conn injected_reason="<<reason<<" open_status="<<open_status<<"\n";
    }
    for (int state: {BTA_GATTC_CONN_ST,BTA_GATTC_DISCOVER_ST,BTA_GATTC_IDLE_ST}) {
        reset(state); inject_disconnect(40);
        assert(open_status==-1 && !deallocated && close_action==(state!=BTA_GATTC_IDLE_ST));
        std::cout<<"state="<<state<<" open_callback=none close_action="<<close_action<<"\n";
    }
}
