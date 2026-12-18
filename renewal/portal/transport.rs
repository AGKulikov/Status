// Included only into the pinned isideload subset by prepare.py.
use reqwest::{Certificate, ClientBuilder, Response};
use rootcause::prelude::*;
use serde::de::DeserializeOwned;
use std::time::Duration;

// Only the authenticated Apple Developer endpoint may invalidate a session.
// Keep this marker separate from arbitrary error messages, Anisette replies,
// network failures and the HTTP status of unauthenticated discovery requests.
#[derive(Debug, thiserror::Error)]
#[error("Apple Developer declined the submitted session")]
struct RejectedSession;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum DeveloperFailure {
    Rejected,
    Network,
    Timeout,
    Response,
}

pub fn check_developer_status(status: u16) -> Result<(), Report> {
    match status {
        200..=299 => Ok(()),
        401 => bail!(RejectedSession),
        _ => bail!("Unsuccessful developer response"),
    }
}

pub fn developer_failure(report: Report) -> DeveloperFailure {
    for cause in report.iter_reports() {
        if cause
            .downcast_current_context::<RejectedSession>()
            .is_some()
        {
            return DeveloperFailure::Rejected;
        }
        let request = match cause.downcast_current_context::<reqwest_middleware::Error>() {
            Some(reqwest_middleware::Error::Reqwest(err)) => Some(err),
            _ => cause.downcast_current_context::<reqwest::Error>(),
        };
        if let Some(err) = request {
            if err.is_timeout() {
                return DeveloperFailure::Timeout;
            }
            if err.is_connect() || err.is_request() || err.is_body() {
                return DeveloperFailure::Network;
            }
        }
    }
    DeveloperFailure::Response
}

pub(crate) fn tls(apple: Option<Certificate>) -> Result<ClientBuilder, Report> {
    let mut roots = webpki_root_certs::TLS_SERVER_ROOT_CERTS
        .iter()
        .map(|c| Certificate::from_der(c.as_ref()))
        .collect::<Result<Vec<_>, _>>()?;
    roots.extend(apple);
    Ok(ClientBuilder::new()
        .tls_certs_only(roots)
        .https_only(true)
        .no_proxy()
        .redirect(reqwest::redirect::Policy::none())
        .timeout(Duration::from_secs(24))
        .connect_timeout(Duration::from_secs(8)))
}

// Apple returns the endpoints for login in a URL bag. Check every dynamic URL,
// even when the request that supplied it was authenticated.
pub fn check_apple(raw: &str) -> Result<(), Report> {
    let u = reqwest::Url::parse(raw)?;
    let apple = u.host_str().is_some_and(|h| h.ends_with(".apple.com"));
    if !apple
        || u.scheme() != "https"
        || !u.username().is_empty()
        || u.password().is_some()
        || u.port().is_some()
        || u.fragment().is_some()
    {
        bail!("Unknown Apple endpoint")
    }
    Ok(())
}

pub(crate) trait Bounded {
    async fn bounded_text(self) -> Result<String, Report>;
    async fn bounded_json<T: DeserializeOwned>(self) -> Result<T, Report>;
}

async fn read(mut r: Response, max: usize) -> Result<Vec<u8>, Report> {
    if r.status().is_redirection() || r.content_length().is_some_and(|n| n > max as u64) {
        bail!("Refused HTTP response");
    }
    let mut bytes = Vec::new();
    while let Some(chunk) = r.chunk().await? {
        if chunk.len() > max - bytes.len() {
            bail!("Oversized HTTP response");
        }
        bytes.extend_from_slice(&chunk);
    }
    Ok(bytes)
}

impl Bounded for Response {
    async fn bounded_text(self) -> Result<String, Report> {
        Ok(String::from_utf8(read(self, 4 * 1024 * 1024).await?)?)
    }
    async fn bounded_json<T: DeserializeOwned>(self) -> Result<T, Report> {
        Ok(serde_json::from_slice(&read(self, 256 * 1024).await?)?)
    }
}
