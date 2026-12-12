// Compiled below the pinned Pie functions in pie_control.py. No IPC and no Android device.
// Numeric values stand in for opaque distinct UUIDs. Registration timing is a test input.
constexpr int OLD=101, OTHER=202, CURRENT=303;
int occupant(tGATT_IF id){
  auto* p=gatt_get_regcb(id);
  return p?p->app_uuid128:0;
}
#include <string>
int main(int argc,char** argv){
  bool ceiling=argc>1 && std::string(argv[1])=="all_old";
  bool sensitivity=argc>1&&std::string(argv[1])=="sweep";
  if(sensitivity)std::cout<<"gap_ms,id,checked,attempted,old_removed,foreign_removed,current_removed\n";
  else std::cout<<"id,profile,policy,snapshot1,snapshot2,at_action,attempted,old_removed,foreign_removed,current_removed,old_gone_ms,reused_ms,app_id\n";
  const char* profiles[]={"gone","native_only","old_visible","old_hidden","pending","shared","foreign","current","race_foreign","race_current"};
  const char* policies[]={"stock","wait","delay","slot","package","twice","atomic","scan","scan_wait","scan_delay","scan_twice","scan_atomic"};
  // Three short intervals and a longer one taken from August logs, no weights inferred.
  int gaps[]={822,1059,1065,3081};
  for(int i=0;i<1000;i++){
    int group=(i/10)%10, replicate=i/100, seq=replicate*10+i%10;
    if(ceiling)group=2;
    int gone=group<2?1100:group==6||group==7?2400:group>=8?8001+(seq*71)%1950:300000;
    int reused=group<6?-1:gone+gaps[seq%4];
    int successor=(group==6||group==8)?OTHER:CURRENT;
    bool readable=group!=3;
    for(int lag:{1500,10,50,100,250,500,800,900,1000,1200,2000,2500}){
    if(!sensitivity&&lag!=1500)continue;
    for(const char* item:policies){
      std::string kind(item);
      if(sensitivity&&kind!="twice")continue;
      if(kind.rfind("scan_",0)==0)kind=kind.substr(5);
      gatt_cb={};gatt_cb.srv_list_info=&empty;idle=acl_idle=-1;cancels=opens=0;
      int cb=1;
      if(seq%2)assert(GATT_Register(777,&cb));
      auto id=GATT_Register(OLD,&cb);assert(id);
      auto bystander=GATT_Register(999,&cb);assert(bystander);
      bool dead=false,reassigned=false;
      auto advance=[&](int t){
        if(!dead && t>=gone){GATT_Deregister(id);dead=true;}
        if(!reassigned && reused>=0 && t>=reused){
          auto newer=GATT_Register(successor,&cb);
          assert(newer==id);reassigned=true;
        }
        return occupant(id);
      };
      int a=advance(8000), b=advance(10500-lag);
      if(!readable)a=b=-1;
      int target=advance(10500);
      // The first three selectors are intentionally unsafe negative controls.
      bool send=kind=="slot" || (kind=="package"&&(b==OLD||b==CURRENT))
             || (kind=="twice"&&a==OLD&&b==OLD)
             || (kind=="atomic"&&a==OLD&&b==OLD&&target==OLD);
      if(send&&target!=0)GATT_Deregister(id);
      int after=occupant(id);
      bool erased=target!=0&&after==0;
      assert(occupant(bystander)==999);
      if(kind=="atomic")assert(!erased||target==OLD);
      if(sensitivity){
        std::cout<<lag<<','<<i<<','<<b<<','<<send<<','<<(erased&&target==OLD)<<','<<(erased&&target==OTHER)<<','<<(erased&&target==CURRENT)<<'\n';
        continue;
      }
      std::cout<<i<<','<<profiles[group]<<','<<item<<','<<a<<','<<b<<','<<target<<','<<send
        <<','<<(erased&&target==OLD)<<','<<(erased&&target==OTHER)<<','<<(erased&&target==CURRENT)
        <<','<<gone<<','<<reused<<','<<+id<<'\n';
    }
  }
}
}
