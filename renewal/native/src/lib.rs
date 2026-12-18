// Default is read-only. A separate, explicitly approved operation may install
// one selected profile in the same validated session as CopyAll + scoped Lookup.
mod install;
mod lookup;
use idevice::{
    ReadWrite, RsdService,
    misagent::MisagentClient,
    remote_pairing::{
        PairableHost, PairableHostInfo, PeerDevice, RemotePairingClient, RpPairingFile,
        RpPairingSocket, connect_tls_psk_tunnel_native,
    },
    rsd::RsdHandshake,
    tcp::adapter::Adapter,
};
use jni::{
    JNIEnv,
    objects::{JByteArray, JObject, JString, JValue},
    sys::jint,
};
use std::{
    cell::{Cell, RefCell},
    net::{IpAddr, Ipv4Addr, SocketAddr},
    panic::{AssertUnwindSafe, catch_unwind},
    time::Duration,
};
use tokio::{
    net::{TcpListener, TcpSocket, TcpStream},
    time::{sleep, timeout},
};

const NAME: &str = "Natro Auto";
type Result<T> = std::result::Result<T, i32>;

struct Call<'a> {
    env: RefCell<JNIEnv<'a>>,
    this: JObject<'a>,
    local: Ipv4Addr,
    peer: Ipv4Addr,
    lookup_pending: Cell<bool>,
    trial: Cell<install::Stage>,
}
impl Call<'_> {
    fn event(&self, kind: i32, msg: &str) -> Result<()> {
        let mut env = self.env.borrow_mut();
        let text = env.new_string(msg).map_err(|_| 99)?;
        env.call_method(
            &self.this,
            "event",
            "(ILjava/lang/String;)V",
            &[JValue::Int(kind), JValue::Object(&text)],
        )
        .map_err(|_| 99)?;
        Ok(())
    }
    fn deliver(&self, kind: i32, data: &[u8]) -> Result<()> {
        let mut env = self.env.borrow_mut();
        let bytes = env.byte_array_from_slice(data).map_err(|_| 99)?;
        env.call_method(
            &self.this,
            "receive",
            "(I[B)V",
            &[JValue::Int(kind), JValue::Object(&bytes)],
        )
        .map_err(|_| 99)?;
        env.delete_local_ref(bytes).map_err(|_| 99)
    }
    fn lookup_targets(&self) -> Result<Option<lookup::Targets>> {
        let mut env = self.env.borrow_mut();
        let text = JString::from(
            env.call_method(&self.this, "lookupTargets", "()Ljava/lang/String;", &[])
                .and_then(|v| v.l())
                .map_err(|_| 99)?,
        );
        if text.is_null() {
            return Ok(None);
        }
        let names: String = env.get_string(&text).map_err(|_| 99)?.into();
        env.delete_local_ref(text).map_err(|_| 99)?;
        Ok(lookup::Targets::parse(&names))
    }
    fn stopped(&self) -> bool {
        self.env
            .borrow_mut()
            .call_method(&self.this, "stopped", "()Z", &[])
            .and_then(|v| v.z())
            .unwrap_or(true)
    }
    async fn cancelled(&self) {
        while !self.stopped() {
            sleep(Duration::from_millis(150)).await;
        }
    }
    fn approved_profile(&self, udid: &str) -> Result<Option<Vec<u8>>> {
        let mut env = self.env.borrow_mut();
        let device = env.new_string(udid).map_err(|_| 99)?;
        let data = JByteArray::from(
            env.call_method(
                &self.this,
                "approvedProfile",
                "(Ljava/lang/String;)[B",
                &[JValue::Object(&device)],
            )
            .and_then(|v| v.l())
            .map_err(|_| 99)?,
        );
        env.delete_local_ref(device).map_err(|_| 99)?;
        if data.is_null() {
            return Ok(None);
        }
        let len = env.get_array_length(&data).map_err(|_| 99)? as usize;
        if !(1..=install::MAX_PROFILE).contains(&len) {
            return Err(50);
        }
        let mut profile = env.convert_byte_array(&data).map_err(|_| 99)?;
        if env.set_byte_array_region(&data, 0, &vec![0; len]).is_err()
            || env.delete_local_ref(data).is_err()
        {
            profile.fill(0);
            return Err(99);
        }
        Ok(Some(profile))
    }
    fn deliver_profiles(&self, kind: i32, mut payload: Vec<Vec<u8>>) -> Result<()> {
        let mut outcome = if payload.len() > 128
            || payload.iter().any(|p| p.len() > install::MAX_PROFILE)
            || payload.iter().map(Vec::len).sum::<usize>() > 8 * 1024 * 1024
        {
            Err(35)
        } else {
            Ok(())
        };
        for item in &mut payload {
            if outcome.is_ok() {
                outcome = self.deliver(kind, item);
            }
            item.fill(0);
        }
        outcome
    }
    async fn pair(&self) -> Result<()> {
        let host = PairableHostInfo::generate(NAME, "Mac17,7");
        // A new random principal on every explicit enrollment, no stable hardware ID.
        let mut record = RpPairingFile::generate(&format!("{NAME}-{:x?}", host.alt_irk));
        let listener = TcpListener::bind((self.local, 0)).await.map_err(|_| 10)?;
        let port = listener.local_addr().map_err(|_| 10)?.port();
        let mut fields = vec![port.to_string(), record.identifier.clone()];
        for (key, value) in host.mdns_txt_records(record.identifier()) {
            fields.push(format!("{key}={value}"));
        }
        self.event(1, &fields.join("\n"))?;
        let stream = loop {
            let (socket, endpoint) = listener.accept().await.map_err(|_| 11)?;
            if endpoint.ip() == self.peer {
                break socket;
            }
        };
        // Retain the local listener until the advertised pairing handshake finishes.
        self.event(2, "")?;
        let mut server = PairableHost::new(RpPairingSocket::new_device(stream), host);
        let mut pin_displayed = false;
        let peer = server
            .accept(&mut record, |pin| {
                pin_displayed = self.event(3, &pin).is_ok();
                std::future::ready(())
            })
            .await
            .map_err(|_| 12)?;
        drop(listener);
        if !pin_displayed || !peer.model.starts_with("iPhone") || !valid(&record) {
            return Err(13);
        }
        let mut bytes = record.to_bytes();
        let result = self.deliver(1, &bytes);
        bytes.fill(0);
        result
    }
    async fn stream(&self, port: u16) -> Result<TcpStream> {
        if port < 1024 {
            return Err(23);
        }
        let socket = TcpSocket::new_v4().map_err(|_| 23)?;
        socket
            .bind(SocketAddr::from((self.local, 0)))
            .map_err(|_| 23)?;
        timeout(
            Duration::from_secs(6),
            socket.connect(SocketAddr::from((self.peer, port))),
        )
        .await
        .map_err(|_| 24)?
        .map_err(|_| 23)
    }
    async fn read(&self, mut record: RpPairingFile, port: u16, id: &str, tag: &str) -> Result<()> {
        if !valid(&record) {
            return Err(20);
        }
        if id.is_empty() || !PeerDevice::validate_auth_tag(record.alt_irk().ok_or(20)?, id, tag) {
            return Err(21);
        }
        self.event(4, "")?;
        let stream = self.stream(port).await?;
        self.event(5, "")?;
        let mut channel = RemotePairingClient::new(RpPairingSocket::new(stream), NAME);
        // Never use connect() here: that would implicitly initiate pairing on failure.
        channel.attempt_pair_verify().await.map_err(|_| 25)?;
        channel
            .validate_pairing(&mut record)
            .await
            .map_err(|_| 26)?;
        self.event(6, "")?;
        let tunnel_port = channel.create_tcp_listener().await.map_err(|_| 27)?;
        let raw = self.stream(tunnel_port).await.map_err(|_| 28)?;
        let tunnel = Box::pin(connect_tls_psk_tunnel_native(raw, channel.encryption_key()))
            .await
            .map_err(|_| 29)?;
        self.event(7, "")?;
        let info = tunnel.info.clone();
        let ours: IpAddr = info.client_address.parse().map_err(|_| 30)?;
        let theirs: IpAddr = info.server_address.parse().map_err(|_| 30)?;
        if !(1280..=65535).contains(&(info.mtu as usize)) || info.server_rsd_port == 0 {
            return Err(30);
        }
        let peer: Box<dyn ReadWrite> = Box::new(tunnel.into_inner());
        let mut adapter = Adapter::new(Box::new(peer), ours, theirs);
        adapter.set_mss(info.mtu as usize - 60);
        let mut link = adapter.to_async_handle();
        let socket = link.connect(info.server_rsd_port).await.map_err(|_| 31)?;
        let mut services = Box::pin(RsdHandshake::new(socket)).await.map_err(|_| 32)?;
        self.event(8, "")?;
        let mut profiles = Box::pin(MisagentClient::connect_rsd(&mut link, &mut services))
            .await
            .map_err(|_| 33)?;
        self.event(9, "")?;
        let payload = profiles.copy_all().await.map_err(|_| 34)?;
        self.deliver_profiles(2, payload)?;
        drop(profiles);
        let Some(targets) = self.lookup_targets()? else {
            return self.deliver(3, lookup::BAD.as_bytes());
        };
        self.event(10, "")?;
        self.lookup_pending.set(true);
        let response = lookup::run(targets, &mut link, &mut services).await;
        self.lookup_pending.set(false);
        if response.len() > lookup::MAX_REPORT {
            return self.deliver(3, lookup::BAD.as_bytes());
        }
        self.deliver(3, response.as_bytes())?;
        let Some(profile) = install::approved(&response, &services, |udid| {
            if self.stopped() {
                return Err(98);
            }
            self.approved_profile(udid)
        })?
        else {
            return Ok(());
        };
        let payload = Box::pin(install::run(
            profile,
            &mut link,
            &mut services,
            &self.trial,
            || self.stopped(),
            |kind| self.event(kind, ""),
        ))
        .await?;
        self.deliver_profiles(4, payload).map_err(|_| 53)
    }
}

fn valid(record: &RpPairingFile) -> bool {
    record.e_private_key.verifying_key() == record.e_public_key
        && record.identifier().len() == 36
        && record.alt_irk().is_some_and(|k| k.len() == 16)
}
fn addr(ip: jint) -> Ipv4Addr {
    Ipv4Addr::from(ip.to_be_bytes())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_ru_natro_renewallab_Bridge_run<'a>(
    mut env: JNIEnv<'a>,
    this: JObject<'a>,
    src: jint,
    dst: jint,
    port: jint,
    id: JString<'a>,
    tag: JString<'a>,
    data: JByteArray<'a>,
) -> jint {
    let result = catch_unwind(AssertUnwindSafe(|| -> Result<()> {
        let (local, peer) = (addr(src), addr(dst));
        if local == peer
            || !local.is_private()
            || !peer.is_private()
            || !(0..=65535).contains(&port)
        {
            return Err(90);
        }
        let id: String = env.get_string(&id).map_err(|_| 91)?.into();
        let tag: String = env.get_string(&tag).map_err(|_| 91)?.into();
        let mut bytes = env.convert_byte_array(&data).map_err(|_| 91)?;
        let context = Call {
            env: RefCell::new(env),
            this,
            local,
            peer,
            lookup_pending: Cell::new(false),
            trial: Cell::new(install::Stage::Read),
        };
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .map_err(|_| 92)?;
        let operation = async {
            if port == 0 && bytes.is_empty() {
                return Box::pin(context.pair()).await;
            }
            if port < 1024 || bytes.len() > 8192 {
                return Err(20);
            }
            let record = RpPairingFile::from_bytes(&bytes).map_err(|_| 20)?;
            Box::pin(context.read(record, port as u16, &id, &tag)).await
        };
        let limit = Duration::from_secs(if port == 0 { 100 } else { 35 });
        let answer = runtime.block_on(async {
            tokio::select! {
                biased;
                _ = context.cancelled() => Err(context.trial.get().interrupted(98)),
                outcome = timeout(limit, Box::pin(operation)) => match outcome {
                    Ok(result) => result,
                    // A slow CopyAll can leave less than six seconds in the total budget.
                    Err(_) if context.lookup_pending.get() => context.deliver(3, lookup::TIMEOUT.as_bytes()),
                    Err(_) => Err(context.trial.get().interrupted(97)),
                },
            }
        });
        bytes.fill(0);
        answer
    }));
    match result {
        Ok(Ok(())) => 0,
        Ok(Err(code)) => code,
        Err(_) => 99,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn address_order() {
        assert_eq!(addr(0xac140a01_u32 as i32), Ipv4Addr::new(172, 20, 10, 1));
    }
    #[test]
    fn enrollment_requires_both_keys_and_peer_irk() {
        let mut record = RpPairingFile::generate("fixture");
        assert!(!valid(&record));
        record.alt_irk = Some(vec![3; 16]);
        assert!(valid(
            &RpPairingFile::from_bytes(&record.to_bytes()).unwrap()
        ));
        record.e_public_key = RpPairingFile::generate("other").e_public_key;
        assert!(!valid(&record));
    }
    #[test]
    fn advertisement_tag_bound_to_record() {
        let info = PairableHostInfo::generate(NAME, "Mac17,7");
        assert!(!info.allows_pinless_pairing);
        let items = info.mdns_txt_records("sample");
        let tag = &items.iter().find(|(k, _)| k == "authTag").unwrap().1;
        assert!(PeerDevice::validate_auth_tag(&info.alt_irk, "sample", tag));
        assert!(!PeerDevice::validate_auth_tag(&info.alt_irk, "other", tag));
    }
}
