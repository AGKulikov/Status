// Natro Profile XL. package.cjs inlines the offline page at build time.
async function run() {
  const view = new WebView();
  await view.loadHTML(/*PAGE*/);
  view.shouldAllowRequest = () => false;
  await view.present(false);
  // Only complete scans can return any data. Never pass log text, file
  // paths, error objects or partially read profiles into Scriptable.
  const raw = await view.evaluateJavaScript("window.takeProfiles()", false);
  if (!raw) return;
  check(typeof raw === "string" && raw.length <= 6 * LIMIT + 4096);
  const fields = JSON.parse(raw);
  check(Array.isArray(fields) && fields.length > 0 && fields.length <= 48);
  for (const field of fields) {
    check(typeof field === "string" && /^[A-Za-z0-9+/]+={0,2}$/.test(field)
      && field.length <= 4 * Math.ceil(LIMIT / 3));
  }
  return await inspectProfiles(JSON.stringify(fields.map(encodedProfile => ({encodedProfile}))));
}
