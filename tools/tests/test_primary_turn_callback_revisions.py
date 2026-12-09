"""Real observer/matcher replay: the GPU can advance while PixelCopy is queued.

The older fixture copied pixels synchronously at request(), before permitting any
native change. This fixture completes the copy at callback time, independently of
the observer's captured texture list, as an asynchronous graphics queue may do.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

try:
    from .test_primary_turn_observer import JAVA, MOD
except ImportError:
    from test_primary_turn_observer import JAVA, MOD


def sources():
    java = dict(JAVA)
    key = 'android/view/PixelCopy.java'
    java[key] = java[key].replace(
        'public boolean delivered;', 'public boolean delivered; private Surface source;')
    java[key] = java[key].replace(
        'Request(Bitmap b,Rect r,OnPixelCopyFinishedListener cb)',
        'Request(Surface s,Bitmap b,Rect r,OnPixelCopyFinishedListener cb)')
    java[key] = java[key].replace('target=b;crop=new Rect(r);', 'source=s;target=b;crop=new Rect(r);')
    java[key] = java[key].replace(
        'delivered=true;callback.onPixelCopyFinished(status);',
        '''delivered=true;
        if(status==SUCCESS)for(int y=0;y<target.h;y++)
            System.arraycopy(source.buffer.pixels,(crop.top+y)*source.buffer.w+crop.left,
                target.pixels,y*target.w,target.w);
        callback.onPixelCopyFinished(status);''')
    java[key] = java[key].replace('new Request(dest,crop,cb)', 'new Request(source,dest,crop,cb)')
    replay = 'ru/natro/navigation/PrimaryTurnReplay.java'
    cases = r'''
        case "callback_later_tile_revision": {
            poll();
            StockTurnTextures.Texture middle=texture(2);middle.source=original.source;
            select(middle);Arrays.fill(screen.pixels,0);paint(first,middle);
            PixelCopy.Request initial=last();initial.finish(0);
            long end=System.nanoTime()+2_000_000_000L;
            while(last()==initial&&System.nanoTime()<end){Handler.drain();Thread.sleep(1);}
            check(last()!=initial,"two separate tiles are necessary for this interleaving");
            StockTurnTextures.Texture newer=texture(3);newer.source=original.source;
            for(int i=0;i<newer.bitmap.pixels.length;i++)newer.bitmap.pixels[i]^=0x00ffffff;
            select(newer);paint(second,newer);
            complete(0);
            check(stored()==null,"later untested revision at a competing turn cannot authorize earlier tile proof");
            break;
        }
        case "callback_intermediate_revision": {
            poll();
            StockTurnTextures.Texture middle=texture(2);middle.source=original.source;
            StockTurnTextures.Texture newer=texture(3);newer.source=original.source;
            for(int i=0;i<newer.bitmap.pixels.length;i++)newer.bitmap.pixels[i]^=0x00ffffff;
            select(newer);StockTurnTextures.recent.put(window,Arrays.asList(middle,original));
            Arrays.fill(screen.pixels,0);paint(second,middle);
            complete(0);s=stored();
            check(s!=null&&s.texture==middle&&s.turn==second,
                "intermediate revision created after request is another exact GPU candidate");
            break;
        }
        case "callback_trial_limit": {
            ArrayList<RouteTurnFrame> many=new ArrayList<>();
            for(int i=0;i<32;i++)many.add(turn(100+i,32,24));
            many.add(second);turns=many;poll();
            StockTurnTextures.Texture advanced=texture(2);advanced.source=original.source;
            select(advanced);Arrays.fill(screen.pixels,0);paint(second,advanced);
            complete(0);
            check(stored()==null,"33 original plus33 new trials cannot exceed the64-trial capture bound");
            break;
        }
        case "callback_advance":
        case "callback_advance_conflict":
        case "callback_advance_new_owner":
        case "callback_advance_association":
        case "callback_advance_route":
        case "callback_advance_blank":
        case "callback_advance_deadline":
        case "callback_advance_budget":
        case "callback_advance_new_geometry":
        case "callback_advance_stationary": {
            check(stored()==null,"first acquisition starts without retained proof");
            poll();
            StockTurnTextures.Texture advanced=texture(2);
            advanced.source=original.source;
            if(which.equals("callback_advance_new_owner"))advanced.source=new Object();
            if(which.equals("callback_advance_association"))advanced.associationRevision=1;
            if(which.equals("callback_advance_new_geometry")) {
                advanced=new StockTurnTextures.Texture(advanced.bitmap,2,.5f,0,true);
                advanced.source=original.source;
            }
            select(advanced);
            Arrays.fill(screen.pixels,0);
            if(!which.equals("callback_advance_blank"))paint(second,advanced);
            if(which.equals("callback_advance_conflict"))paint(first,advanced);
            if(which.equals("callback_advance_route")){epoch++;poll();}
            if(which.equals("callback_advance_budget"))limitCapture(1);
            if(which.equals("callback_advance_deadline"))SystemClock.now+=901;
            if(which.equals("callback_advance_route")) {
                PixelCopy.requests.get(0).finish(0);Handler.drain();
                check(stored()==null,"late old-route copy must not commit");
                break;
            }
            complete(0);s=stored();
            boolean positive=which.equals("callback_advance")||which.equals("callback_advance_stationary");
            if(positive) {
                check(s!=null&&s.texture==advanced&&s.turn==second,
                    "exact new GPU pixels must acquire first proof despite queued native revision");
                check(s.sampledAt==10000,"callback cannot move proof start time forward");
                if(which.equals("callback_advance_stationary")) {
                    SystemClock.now=s.sampledAt+PrimaryTurnSample.FRESH_MS;
                    check(poll()==null,"callback proof still expires at original deadline");
                }
            } else check(s==null,"changed scope, unresolved geometry, ambiguity or incomplete work cannot authorize proof");
            break;
        }
'''
    java[replay] = java[replay].replace('        default: throw new AssertionError(which);',
                                      cases + '        default: throw new AssertionError(which);')
    return java


class PrimaryTurnCallbackRevisionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.work = tempfile.TemporaryDirectory()
        out = Path(cls.work.name)
        paths = []
        for name, body in sources().items():
            file = out / name
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(body)
            paths.append(str(file))
        paths += [str(MOD / (name + '.java')) for name in
                  ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods']]
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(out), *paths], check=True)

    @classmethod
    def tearDownClass(cls):
        cls.work.cleanup()

    def case(self, name):
        subprocess.run(['java', '-cp', self.work.name, 'ru.natro.navigation.PrimaryTurnReplay', name], check=True)

    def test_first_proof_of_gpu_revision_completed_during_copy(self):
        self.case('callback_advance')

    def test_callback_preserves_original_freshness(self):
        self.case('callback_advance_stationary')

    def test_intermediate_gpu_revision(self):
        self.case('callback_intermediate_revision')

    def test_complete_universe_and_trial_bound(self):
        self.case('callback_later_tile_revision')
        self.case('callback_trial_limit')

    def test_scope_ambiguity_and_work_guards(self):
        for name in ['conflict', 'new_owner', 'association', 'route', 'blank', 'deadline', 'budget', 'new_geometry']:
            with self.subTest(name=name):
                self.case('callback_advance_' + name)


if __name__ == '__main__':
    unittest.main()
