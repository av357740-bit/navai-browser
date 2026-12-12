/**
 * Clean NavAI Cyan-Sky-Blue OAuth 2.1 PKCE 1-Tap Authorization HTML page
 * for connecting ChatGPT, Claude, Gemini, or any OAuth 2.1 MCP client.
 */
export function renderOAuthAuthorizePage(params: {
  clientId: string;
  redirectUri: string;
  state: string;
  codeChallenge: string;
  codeChallengeMethod: string;
  scope: string;
  errorMessage?: string;
}): string {
  const esc = (v: string) =>
    v
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');

  const errorBanner = params.errorMessage
    ? `<div class="err">${esc(params.errorMessage)}</div>`
    : '';

  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>Connect AI to NavAI Browser</title>
<style>
  body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#071A26;color:#E6F7FF;font-family:system-ui,-apple-system,sans-serif;padding:20px;}
  .card{width:100%;max-width:440px;background:#0C2535;border:1px solid rgba(0,212,255,.35);border-radius:20px;padding:24px;box-shadow:0 20px 50px rgba(0,0,0,.4);}
  .badge{display:inline-block;background:rgba(0,212,255,.15);color:#38BDF8;padding:4px 10px;border-radius:999px;font-size:12px;font-weight:700;margin-bottom:10px;}
  h1{margin:0 0 8px;font-size:21px;color:#fff;}
  p{margin:0 0 16px;font-size:13.5px;line-height:1.5;color:#B5DCEB;}
  label{display:block;font-size:12px;font-weight:600;color:#7DD3FC;margin-bottom:6px;}
  input[type="text"],input[type="password"]{width:100%;box-sizing:border-box;padding:12px;border-radius:12px;border:1px solid rgba(56,189,248,.4);background:#071A26;color:#fff;font-family:monospace;font-size:13px;margin-bottom:14px;}
  button{width:100%;padding:13px;border:none;border-radius:12px;background:#0284C7;color:#fff;font-size:15px;font-weight:700;cursor:pointer;}
  button:hover{background:#0369A1;}
  .err{background:rgba(239,68,68,.16);border:1px solid rgba(239,68,68,.5);color:#FCA5A5;padding:10px 12px;border-radius:10px;font-size:13px;margin-bottom:14px;}
  .foot{margin-top:16px;font-size:11.5px;color:#7FA6BA;text-align:center;}
</style>
</head>
<body>
  <div class="card">
    <span class="badge">NavAI Browser · OAuth 2.1 PKCE</span>
    <h1>Authorize AI Connector</h1>
    <p>Paste your <strong>Bearer Token</strong> from <em>NavAI Browser &rarr; AI Connectors</em> to grant permanent live screen access until you tap Terminate. Zero personal data is ever stored on this bridge.</p>
    ${errorBanner}
    <form method="POST" action="/oauth/authorize">
      <input type="hidden" name="client_id" value="${esc(params.clientId)}" />
      <input type="hidden" name="redirect_uri" value="${esc(params.redirectUri)}" />
      <input type="hidden" name="state" value="${esc(params.state)}" />
      <input type="hidden" name="code_challenge" value="${esc(params.codeChallenge)}" />
      <input type="hidden" name="code_challenge_method" value="${esc(params.codeChallengeMethod)}" />
      <input type="hidden" name="scope" value="${esc(params.scope)}" />
      <label for="bearer_token">NavAI Connector Bearer Token</label>
      <input id="bearer_token" name="bearer_token" type="password" required placeholder="navai_live_..." autocomplete="off" />
      <button type="submit">Approve &amp; Connect AI</button>
    </form>
    <div class="foot">Zero-PII · Manual Submit &amp; Upload Shield · Powered by Pravej Ahmad</div>
  </div>
</body>
</html>`;
}
