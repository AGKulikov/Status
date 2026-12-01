/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.app.Application;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.IBinder;
import androidx.core.app.CoreComponentFactory;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class NavigatorDiagnosticComponentFactoryTest {
    static final Application APP=new Application();
    static final Activity ACTIVITY=new Activity();
    static final Provider PROVIDER=new Provider();
    static final Receiver RECEIVER=new Receiver();
    static final TestService SERVICE=new TestService();
    static final Error ORIGINAL=new LinkageError("original component failure");
    public static class WrappedApp extends Application implements CoreComponentFactory.CompatWrapped {
        public Object getWrapper(){return APP;}
    }
    public static class WrappedActivity extends Activity implements CoreComponentFactory.CompatWrapped {
        public Object getWrapper(){return ACTIVITY;}
    }
    public static class Provider extends ContentProvider {
        public boolean onCreate(){throw new AssertionError("Factory must not call provider onCreate");}
        public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){return null;}
        public String getType(Uri uri){return null;}
        public Uri insert(Uri uri,ContentValues values){return null;}
        public int delete(Uri uri,String selection,String[] args){return 0;}
        public int update(Uri uri,ContentValues values,String selection,String[] args){return 0;}
    }
    public static class WrappedProvider extends Provider implements CoreComponentFactory.CompatWrapped {
        public Object getWrapper(){return PROVIDER;}
    }
    public static class Receiver extends BroadcastReceiver {
        public void onReceive(Context context,Intent intent){}
    }
    public static class WrappedReceiver extends Receiver implements CoreComponentFactory.CompatWrapped {
        public Object getWrapper(){return RECEIVER;}
    }
    public static class TestService extends Service { public IBinder onBind(Intent intent){return null;} }
    public static class WrappedService extends TestService implements CoreComponentFactory.CompatWrapped {
        public Object getWrapper(){return SERVICE;}
    }
    public static class FailedApp extends Application { public FailedApp(){throw ORIGINAL;} }
    public static class FailedWrapper extends Provider implements CoreComponentFactory.CompatWrapped {
        public Object getWrapper(){throw ORIGINAL;}
    }
    @Test public void originalCompatWrappersRemainForAllFiveComponentTypes() throws Exception {
        NavigatorDiagnosticComponentFactory f=new NavigatorDiagnosticComponentFactory();
        ClassLoader loader=getClass().getClassLoader();Intent intent=new Intent("test");
        assertSame(APP,f.instantiateApplication(loader,WrappedApp.class.getName()));
        assertSame(ACTIVITY,f.instantiateActivity(loader,WrappedActivity.class.getName(),intent));
        assertSame(PROVIDER,f.instantiateProvider(loader,WrappedProvider.class.getName()));
        assertSame(RECEIVER,f.instantiateReceiver(loader,WrappedReceiver.class.getName(),intent));
        assertSame(SERVICE,f.instantiateService(loader,WrappedService.class.getName(),intent));
        assertEquals(CoreComponentFactory.class,f.getClass().getMethod("instantiateReceiver",ClassLoader.class,String.class,Intent.class).getDeclaringClass());
        assertEquals(CoreComponentFactory.class,f.getClass().getMethod("instantiateService",ClassLoader.class,String.class,Intent.class).getDeclaringClass());
    }
    @Test public void constructorWrapperAndClassLoaderExceptionsRemainExact() throws Exception {
        NavigatorDiagnosticComponentFactory f=new NavigatorDiagnosticComponentFactory();
        try {f.instantiateApplication(getClass().getClassLoader(),FailedApp.class.getName());fail();}
        catch(Error failure){assertSame(ORIGINAL,failure);}
        try {f.instantiateProvider(getClass().getClassLoader(),FailedWrapper.class.getName());fail();}
        catch(Error failure){assertSame(ORIGINAL,failure);}
        final ClassNotFoundException missing=new ClassNotFoundException("original loader failure");
        ClassLoader loader=new ClassLoader(getClass().getClassLoader()){
            @Override public Class<?> loadClass(String name)throws ClassNotFoundException {throw missing;}
        };
        try {f.instantiateApplication(loader,"missing.Type");fail();}
        catch(ClassNotFoundException failure){assertSame(missing,failure);}
    }
    @Test public void diagnosticLinkageFailureDoesNotReplaceOriginalFactoryWork() throws Exception {
        final String factoryName=NavigatorDiagnosticComponentFactory.class.getName();
        ClassLoader isolated=new ClassLoader(getClass().getClassLoader()){
            @Override protected Class<?> loadClass(String name,boolean resolve)throws ClassNotFoundException {
                if(name.equals("ru.natro.navigation.NavigatorStartupDiagnostics"))throw new NoClassDefFoundError("diagnostics unavailable");
                if(!name.equals(factoryName))return super.loadClass(name,resolve);
                Class<?> defined=findLoadedClass(name);
                if(defined!=null)return defined;
                try(InputStream in=getParent().getResourceAsStream(name.replace('.','/')+".class")){
                    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;
                    while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                    byte[] data=out.toByteArray();defined=defineClass(name,data,0,data.length);
                    if(resolve)resolveClass(defined);return defined;
                }catch(java.io.IOException error){throw new ClassNotFoundException(name,error);}
            }
        };
        AppComponentFactory f=(AppComponentFactory)isolated.loadClass(factoryName).newInstance();
        assertSame(APP,f.instantiateApplication(getClass().getClassLoader(),WrappedApp.class.getName()));
        assertSame(PROVIDER,f.instantiateProvider(getClass().getClassLoader(),WrappedProvider.class.getName()));
    }
}
