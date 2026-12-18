use super::{Action, Callbacks, Error, MAX_SESSION, Request, Result, Secret, run};
use jni::{
    JNIEnv, JavaVM,
    objects::{GlobalRef, JByteArray, JClass, JObject, JString, JValue},
    sys::jint,
};
use std::{
    panic::{AssertUnwindSafe, catch_unwind},
    sync::Mutex,
};
use zeroize::Zeroizing;

struct Java {
    jvm: JavaVM,
    receiver: GlobalRef,
}

impl Java {
    fn deliver(&self, name: &str, bytes: &[u8]) -> jni::errors::Result<bool> {
        let mut env = self.jvm.get_env()?;
        let array = env.byte_array_from_slice(bytes)?;
        let accepted = env.call_method(
            &self.receiver,
            name,
            "([B)Z",
            &[JValue::Object(array.as_ref())],
        );
        if env.exception_check()? {
            env.exception_clear()?;
        }
        env.set_byte_array_region(&array, 0, &vec![0; bytes.len()])?;
        accepted?.z()
    }
}

impl Callbacks for Java {
    fn code(&self) -> Option<Secret> {
        let mut env = self.jvm.get_env().ok()?;
        let value = env
            .call_method(&self.receiver, "askCode", "()[B", &[])
            .ok()?
            .l()
            .ok()?;
        if value.is_null() {
            return None;
        }
        let bytes = JByteArray::from(value);
        let n = env.get_array_length(&bytes).ok()?;
        if n != 6 {
            if (1..=1024).contains(&n) {
                env.set_byte_array_region(&bytes, 0, &vec![0; n as usize])
                    .ok()?;
            }
            return None;
        }
        let code = Zeroizing::new(env.convert_byte_array(&bytes).ok()?);
        env.set_byte_array_region(&bytes, 0, &[0; 6]).ok()?;
        Some(code)
    }
    fn session(&self, data: &[u8]) -> bool {
        self.deliver("saveSession", data).unwrap_or(false)
    }
    fn profile(&self, data: &[u8]) -> bool {
        self.deliver("receive", data).unwrap_or(false)
    }
}

fn read(env: &JNIEnv, bytes: &JByteArray, limit: usize) -> Result<Secret> {
    if bytes.is_null() {
        return Err(Error::Input);
    }
    let n = env.get_array_length(bytes).map_err(|_| Error::Input)? as usize;
    if n == 0 || n > limit {
        return Err(Error::Input);
    }
    env.convert_byte_array(bytes)
        .map(Zeroizing::new)
        .map_err(|_| Error::Input)
}

static SERIAL: Mutex<()> = Mutex::new(());

/// Called by ApplePortal.request on a worker, never by an exported component.
/// No exception payload or error chain crosses JNI.
#[unsafe(no_mangle)]
pub extern "system" fn Java_ru_natro_renewallab_ApplePortal_request(
    mut env: JNIEnv,
    _class: JClass,
    login: JByteArray,
    password: JByteArray,
    session: JByteArray,
    team: JString,
    bundle: JString,
    cb: JObject,
) -> jint {
    let result = catch_unwind(AssertUnwindSafe(|| -> Result<()> {
        let _guard = SERIAL.try_lock().map_err(|_| Error::Cancelled)?;
        if cb.is_null() || team.is_null() || bundle.is_null() {
            return Err(Error::Input);
        }
        let action = if session.is_null() {
            Action::Login(read(&env, &login, 512)?, read(&env, &password, 1024)?)
        } else if login.is_null() && password.is_null() {
            Action::Resume(read(&env, &session, MAX_SESSION)?)
        } else {
            return Err(Error::Input);
        };
        let team = env.get_string(&team).map_err(|_| Error::Input)?.into();
        let bundle = env.get_string(&bundle).map_err(|_| Error::Input)?.into();
        let callbacks = Java {
            jvm: env.get_java_vm().map_err(|_| Error::Internal)?,
            receiver: env.new_global_ref(cb).map_err(|_| Error::Internal)?,
        };
        run(
            Request {
                action,
                team,
                bundle,
            },
            &callbacks,
        )
    }))
    .unwrap_or(Err(Error::Internal));
    if env.exception_check().unwrap_or(true) {
        let _ = env.exception_clear();
        return Error::Internal as jint;
    }
    result.map_or_else(|e| e as jint, |_| 0)
}
