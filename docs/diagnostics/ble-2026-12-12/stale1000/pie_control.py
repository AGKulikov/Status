"""Exercise Pie GATT slot and holder handling, without Binder, controller or device.
python3 -B pie_control.py /path/to/Android/system/bt > pie_control.tsv
Uses unmodified function bodies from c14502c0076a552f1cd9b0ab4ca6dd13991e96a5.
"""
from pathlib import Path
import tempfile, hashlib, subprocess, sys
files={
'gatt/gatt_api.cc':'becdc254b37c1f99307e61fab5ca3d69f5bbf77218b1b59f5cd84ee1faf16902',
'gatt/gatt_main.cc':'3b82b4ea2325a8cfe3e78745045cabce969072b0f8241e8e8f50716e20e02205',
'gatt/gatt_utils.cc':'bc4f3d9b060b4b67ecea9438871d6b3a03594d673416b825e8e17dfa565b829a',
'include/gatt_api.h':'e55f0c77f9d91a4b7cbfb2309b41c91b99453849aca79b437a0497c2cf819fd2'}
lines=[]
for f,digest in files.items():
    raw=(Path(sys.argv[1])/'stack'/f).read_bytes()
    if hashlib.sha256(raw).hexdigest()!=digest:raise ValueError(f)
    lines.append(raw.decode().splitlines())
def extract(i,a,b):
    return '\n'.join(lines[i][a-1:b])+'\n'
cpp=r"""
#include <cassert>
#include <cstdint>
#include <cstring>
#include <iostream>
#include <set>
#include <vector>
struct Null {template<class T>Null& operator<<(T){return *this;}};
#define LOG(x) Null{}
#define VLOG(x) Null{}
#define StringPrintf(...) 0
using tGATT_IF=uint8_t;
using Uuid=int;using RawAddress=int;using tGATT_CBACK=int;
using tBT_TRANSPORT=int;using tGATT_CH_STATE=int;
enum {GATT_CH_CLOSE,GATT_CH_CONN,GATT_CH_OPEN,GATT_CH_CFG,GATT_CH_CLOSING};
enum {GATT_MAX_APPS=4,GATT_MAX_PHY_CHANNEL=1,GATT_CL_MAX_LCB=1,BT_TRANSPORT_LE=2,L2CAP_ATT_CID=4,BT_PSM_ATT=31};
struct tGATT_REG{bool in_use;tGATT_IF gatt_if;Uuid app_uuid128;int app_cb;};
struct tGATT_TCB{bool in_use;int tcb_idx,transport,peer_bda,att_lcid,state,pending_ind_q;std::set<tGATT_IF> app_hold_link;};
struct tGATT_CLCB{bool in_use;tGATT_TCB *p_tcb;tGATT_REG *p_reg;int gatt_rsp_timer_ent;};
struct service{int gatt_if,s_hdl;};
std::vector<service> empty;
struct Cb {tGATT_REG cl_rcb[4];tGATT_TCB tcb[1];tGATT_CLCB clcb[1];std::vector<service>* srv_list_info;} gatt_cb;
int idle=-1,acl_idle=-1,cancels=0,opens=0;
auto* gatt_find_tcb_by_addr(int,int){return &gatt_cb.tcb[0];}
int gatt_get_ch_state(tGATT_TCB* t){return t->state;}
void gatt_set_ch_state(tGATT_TCB* t,int st){t->state=st;}
int BTM_GetHCIConnHandle(int,int){return gatt_cb.tcb[0].state==GATT_CH_OPEN?7:0xffff;}
bool L2CA_SetFixedChannelTout(int,int,int n){idle=n;return true;}
void L2CA_SetIdleTimeoutByBdAddr(int,int n,int){acl_idle=n;}
bool L2CA_CancelBleConnectReq(int){++cancels;return true;}
bool L2CA_ConnectFixedChnl(int,int,int){++opens;return true;}
bool L2CA_SetIdleTimeout(int,int,bool){abort();}
int L2CA_ConnectReq(int,int){abort();}
bool L2CA_RemoveFixedChnl(int,int){abort();}
bool L2CA_DisconnectReq(int){abort();}
void fixed_queue_free(int,void*){abort();}
tGATT_TCB* gatt_allocate_tcb_by_bdaddr(int,int){abort();}
void alarm_cancel(int){abort();}
void gatt_clcb_dealloc(tGATT_CLCB*){abort();}
void GATTS_StopService(int){abort();}
void gatt_free_srvc_db_buffer_app_id(int){}
void gatt_deregister_bgdev_list(int){}
"""
for section in [(3,545,551),(2,836,854),(0,905,927),(1,194,210),(1,224,255),(1,267,290),(1,303,338),(1,349,394),(2,1107,1121),(0,943,976),(0,989,1041)]:
    cpp+=extract(*section)
cpp+=r"""
int main(){
 std::cout<<"initial\tother_holder\tcancel_pending_first\tidle_s\tacl_idle_s\tcancel_requests\tclosing\tid_reused\topen_accepted\tnew_l2cap_opens\tstale_id_removes_new\n";
 for(bool up:{false,true})for(bool shared:{false,true})for(bool cancel:{false,true}){
  if(up&&cancel)continue;
  gatt_cb={};gatt_cb.srv_list_info=&empty;idle=acl_idle=-1;cancels=opens=0;
  auto& t=gatt_cb.tcb[0];t.in_use=true;t.state=up?GATT_CH_OPEN:GATT_CH_CONN;t.transport=BT_TRANSPORT_LE;t.att_lcid=L2CAP_ATT_CID;
  int callback=1;
  auto old=GATT_Register(100,&callback);t.app_hold_link.insert(old);
  auto other=GATT_Register(200,&callback);if(shared)t.app_hold_link.insert(other);
  if(cancel)assert(gatt_cancel_open(old,0));
  GATT_Deregister(old);
  assert(!gatt_get_regcb(old)&&gatt_get_regcb(other));
  assert(t.app_hold_link.size()==size_t(shared));
  assert(idle==(up&&!shared?1:-1)&&acl_idle==idle);
  assert(cancels==int(cancel&&!shared));
  auto next=GATT_Register(300,&callback);assert(next==old);
  bool ok=gatt_act_connect(gatt_get_regcb(next),0,BT_TRANSPORT_LE,false,1);
  assert(ok==!(cancel&&!shared));
  assert(opens==int(up&&!shared));
  bool closing=t.state==GATT_CH_CLOSING;
  int initialIdle=idle,initialAclIdle=acl_idle;
  // Counterfactual negative control: a delayed operation carries only the old number.
  GATT_Deregister(old);
  bool gone=!gatt_get_regcb(next);assert(gone&&gatt_get_regcb(other));
  std::cout<<(up?"open":"pending")<<'\t'<<shared<<'\t'<<cancel<<'\t'<<initialIdle<<'\t'<<initialAclIdle<<'\t'<<cancels<<'\t'<<closing<<'\t'<<(next==old)<<'\t'<<ok<<'\t'<<opens<<'\t'<<gone<<'\n';
 }
}
"""
with tempfile.TemporaryDirectory() as d:
    src=Path(d)/'control.cc'
    src.write_text(cpp)
    exe=Path(d)/'control'
    subprocess.run(['g++','-std=c++17','-O1',str(src),'-o',str(exe)],check=True)
    subprocess.run([str(exe)],check=True)
