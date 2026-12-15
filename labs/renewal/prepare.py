"""Materialize only the pinned crate in the ignored build directory; never edit Cargo's cache."""
import hashlib
from pathlib import Path
import shutil
import subprocess
import tarfile

base = Path(__file__).resolve().parent / 'build'
base.mkdir(exist_ok=True)
archive = base / 'idevice-0.1.68.crate'
if not archive.is_file():
    subprocess.run(['curl','-fsSL','--retry','3',
                    'https://static.crates.io/crates/idevice/idevice-0.1.68.crate',
                    '-o',str(archive)],check=True)
if hashlib.sha256(archive.read_bytes()).hexdigest() != 'f5d7799c8497cef60ddfd38f7d92e267b9fa5d0b18e7691d31041453007400ca':
    raise RuntimeError('idevice digest mismatch')
folder = base/'idevice-0.1.68'
if folder.exists():
    shutil.rmtree(folder)
with tarfile.open(archive) as tar:
    tar.extractall(base, filter='data')
rp = folder/'src/remote_pairing'
def replace(file, old, new):
    path = rp / file
    text = path.read_text()
    if text.count(old) != 1:
        raise RuntimeError('Unexpected dependency code: '+old)
    path.write_text(text.replace(old,new))

# Reject failed verification, malformed framing and truncated/padded records.
replace('tls_psk.rs', 'if plaintext[4..] == server_vd {',
        'if plaintext == make_handshake(HS_FINISHED, &server_vd) {')
replace('tls_psk.rs', 'debug!("Server Finished verify_data mismatch (continuing anyway)");',
        'return Err(IdeviceError::UnexpectedResponse("TLS Finished rejected".into()));')
replace('tls_psk.rs', 'let content_len = decrypted.len() - (pad_value + 1);',
        '''let content_len = decrypted.len().checked_sub(pad_value + 1)
        .filter(|&n| decrypted[n..].iter().all(|&p| p as usize == pad_value))
        .ok_or_else(|| IdeviceError::UnexpectedResponse("TLS padding rejected".into()))?;''')
replace('tunnel.rs', 'let response_body = &response_data[body_start..body_start + body_len];',
        '''let response_body = response_data.get(body_start..body_start + body_len)
        .ok_or_else(|| IdeviceError::UnexpectedResponse("Truncated tunnel response".into()))?;''')
