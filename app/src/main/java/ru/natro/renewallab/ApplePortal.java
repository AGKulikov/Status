package ru.natro.renewallab;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/**
 * In-process provider. No socket for incoming requests, no external intents and no
 * saved Apple password. The phone's transport and the portal have separate trust.
 * JNI borrows its inputs and clears its callback arrays when the callback returns.
 */
final class ApplePortal {
    private ApplePortal() {}
    private static native int request(byte[] login, byte[] password, byte[] session,
            String team, String bundle, Object callbacks);
    interface Client {
        int call(byte[] login, byte[] password, byte[] session, String team, String bundle, Object callbacks);
    }
    static final Client NATIVE = (user,pass,session,team,bundle,cb) -> {
        System.loadLibrary("natroportal");
        return request(user,pass,session,team,bundle,cb);
    };
    interface Challenge { byte[] code(); }
    // Package-visible for JVM tests with a fake Client.
    static final class Callbacks {
        final BooleanSupplier valid;
        final Challenge challenge;
        boolean asked, refused;
        byte[] received;
        Callbacks(BooleanSupplier valid, Challenge challenge) {
            this.valid=valid; this.challenge=challenge;
        }
        public byte[] askCode() {
            if(challenge==null || asked || received!=null || !valid.getAsBoolean()) {
                refused=true; return null;
            }
            asked=true;
            byte[] answer=challenge.code();
            if(answer==null || !valid.getAsBoolean()) {
                wipe(answer); refused=true; return null;
            }
            return answer;
        }
        public boolean saveSession(byte[] bytes) { return accept(bytes,true,65536); }
        public boolean receive(byte[] bytes) { return accept(bytes,false,Trial.MAX); }
        private boolean accept(byte[] data, boolean login, int limit) {
            if(refused || login!=(challenge!=null) || received!=null || !valid.getAsBoolean()
                    || data==null || data.length==0 || data.length>limit) {
                refused=true; return false;
            }
            received=data.clone();
            return true;
        }
    }
    static void wipe(byte[] b) { if(b!=null) Arrays.fill(b,(byte)0); }

    static byte[] exchange(Client api, Profiles.Entry target, BooleanSupplier valid,
                           byte[] user,byte[] password,byte[] session, Challenge challenge)
            throws Cycle.SourceFailure {
        return exchangeTarget(api,target,valid,user,password,session,challenge,false);
    }
    static byte[] exchangeAll(Client api, Profiles.Entry target, BooleanSupplier valid,
                              byte[] user,byte[] password,byte[] session, Challenge challenge)
            throws Cycle.SourceFailure {
        return exchangeTarget(api,target,valid,user,password,session,challenge,true);
    }
    private static byte[] exchangeTarget(Client api, Profiles.Entry target, BooleanSupplier valid,
                           byte[] user,byte[] password,byte[] session, Challenge challenge,boolean all)
            throws Cycle.SourceFailure {
        Callbacks cb=new Callbacks(valid,challenge);
        try {
            if(all) {
                if(target==null || !target.team.matches("[A-Z0-9]{10}") || target.appId.length()<=11 ||
                        !target.appId.substring(0,11).matches("[A-Z0-9]{10}[.]") ||
                        !Profiles.validBundle(target.bundle()) || !target.digest.matches("[A-F0-9]{64}"))
                    throw failure(5);
            } else if(target==null || !target.isTest() || !target.team.matches("[A-Z0-9]{10}")
                    || !target.appId.startsWith(target.team+".")
                    || !(target.bundle().equals(Profiles.TEST) ||
                        target.bundle().equals(Profiles.TEST+"."+target.team))) throw failure(5);
            if(challenge!=null) {
                if(session!=null || user==null || user.length==0 || user.length>320 ||
                        password==null || password.length==0 || password.length>1024) throw failure(1);
            } else if(user!=null || password!=null || session==null ||
                    session.length==0 || session.length>65536) throw failure(3);
            if(!valid.getAsBoolean()) throw failure(7);
            int code=api.call(user,password,session,target.team,(all?"@all/":"")+target.bundle(),cb);
            if(code!=0) throw failure(code);
            if(cb.refused || cb.received==null || !valid.getAsBoolean()) throw failure(7);
            byte[] output=cb.received;
            cb.received=null;
            return output;
        } catch(LinkageError|RuntimeException error) { throw failure(9); }
        finally { wipe(cb.received); wipe(user); wipe(password); wipe(session); }
    }
    static Cycle.SourceFailure failure(int code) {
        String message;
        switch(code) {
            case 1: message="Проверьте данные входа."; break;
            case 2: message="Не удалось связаться с Apple или Anisette. Проверьте интернет."; break;
            case 3: message="Не удалось подтвердить вход в Apple. Проверьте учётную запись и повторите вход."; break;
            case 4: message="Apple запрашивает подтверждение. Войдите заново и проверьте код."; break;
            case 5: message="В выбранной учётной записи не найден точный идентификатор приложения или его команда."; break;
            case 6: message="Не удалось получить данные от Apple. Проверьте доступ к сервису и повторите проверку."; break;
            case 7: message="Операция отменена. Профиль не отправлен."; break;
            case 8: message="Истекло время ответа. Профиль не отправлен."; break;
            default: message="Модуль входа Apple недоступен или завершил работу с ошибкой."; break;
        }
        return new Cycle.SourceFailure(code,message);
    }
}
