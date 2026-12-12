package lab;
import org.junit.runner.*;
import org.junit.runner.notification.*;
public final class TestList extends RunListener {
    @Override public void testStarted(Description d){System.out.println("RUN " + d.getClassName() + "." + d.getMethodName());}
    @Override public void testAssumptionFailure(Failure f){System.out.println("SKIP " + f);}
    @Override public void testIgnored(Description d){System.out.println("SKIP " + d);}
    @Override public void testFailure(Failure f){System.out.println("FAIL " + f.getTrace());}
    public static void main(String[] args) throws Exception {
        Class<?>[] classes = new Class<?>[args.length];
        for(int i=0;i<args.length;i++)classes[i]=Class.forName(args[i]);
        JUnitCore runner = new JUnitCore();
        runner.addListener(new TestList());
        Result result = runner.run(classes);
        System.out.printf("Tests=%d failures=%d ignored=%d assumptions=%d%n",result.getRunCount(),result.getFailureCount(),result.getIgnoreCount(),result.getAssumptionFailureCount());
        if (!result.wasSuccessful() || result.getIgnoreCount()!=0 || result.getAssumptionFailureCount()!=0) System.exit(1);
        System.exit(0);
    }
}
