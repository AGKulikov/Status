#include <cassert>
#include <cstdint>
#include <iostream>
#include <set>
struct Sink { template<class T> Sink& operator<<(T) { return *this; } };
#define LOG(level) Sink()
#define VLOG(level) Sink()
using tGATT_IF=uint8_t;
using RawAddress=int;
using tBT_TRANSPORT=int;
constexpr int BT_TRANSPORT_LE=2;
struct tGATT_REG { uint8_t gatt_if; } reg{12};
struct tGATT_TCB {
    uint8_t tcb_idx=7;
    int pending_ind_q=0, att_lcid=0;
    int state=0;
    int address=22;
    std::set<int> app_hold_link;
} link1,link2;
int starts=0,allocations=0;
bool active=true;
tGATT_REG* gatt_get_regcb(int id){return active && id==reg.gatt_if ? &reg : nullptr;}
tGATT_TCB* gatt_find_tcb_by_addr(int a,int transport){
    assert(transport==BT_TRANSPORT_LE);
    if(link1.address==a)return &link1;
    return link2.address==a ? &link2 : nullptr;
}
int gatt_get_ch_state(tGATT_TCB* t){return t->state;}
tGATT_TCB* gatt_allocate_tcb_by_bdaddr(int a,int){
    ++allocations; link2.address=a; link2.tcb_idx=8;return &link2;
}
constexpr int L2CAP_ATT_CID=4, BT_PSM_ATT=31;
void gatt_set_ch_state(tGATT_TCB* t,int state){t->state=state;}
bool L2CA_ConnectFixedChnl(int cid,int a,int){
    assert(cid==L2CAP_ATT_CID && (a==22 || a==33)); ++starts; return true;
}
int L2CA_ConnectReq(int,int){std::abort();}
void fixed_queue_free(int,void*) { std::abort(); }
void gatt_update_app_use_link_flag(int id,tGATT_TCB* t,bool hold,bool){
    assert(hold); t->app_hold_link.insert(id);
}
bool gatt_update_auto_connect_dev(int,bool,int){std::abort();}
#include "gatt.inc"

int main(){
    struct Case { const char* name; int state; bool held, registered; int peer;
                  bool accepted; int calls; bool ready; };
    for (auto c : {
         Case{"held",GATT_CH_OPEN,true,true,22,true,0,true},
         Case{"released",GATT_CH_OPEN,false,true,22,true,1,true},
         Case{"closing",GATT_CH_CLOSING,true,true,22,false,0,false},
         Case{"other_peer",GATT_CH_OPEN,true,true,33,true,1,false},
         Case{"no_registration",GATT_CH_OPEN,true,false,22,false,0,false},
         Case{"connecting",GATT_CH_CONN,true,true,22,true,0,false}}){
        starts=allocations=0; link1={};link2={};link2.address=-1;
        active=c.registered;
        if(c.held)link1.app_hold_link.insert(11);
        link1.state=c.state;
        bool ok=GATT_Connect(12,c.peer,true,BT_TRANSPORT_LE,false,1);
        assert(ok==c.accepted && starts==c.calls && allocations==(c.peer!=22));
        auto* t=gatt_find_tcb_by_addr(c.peer,BT_TRANSPORT_LE);
        assert(t && t->app_hold_link.count(12)==size_t(c.accepted));
        uint16_t id=0;
        bool immediate=ok && GATT_GetConnIdIfConnected(12,c.peer,&id,BT_TRANSPORT_LE);
        assert(immediate==c.ready);
        if(immediate)assert(id==GATT_CREATE_CONN_ID(7,12) && id!=GATT_CREATE_CONN_ID(7,11));
        std::cout<<c.name<<" accepted="<<ok<<" lower_link_requests="<<starts
                 <<" immediate_id="<<immediate<<"\n";
    }
}
