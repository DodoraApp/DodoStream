import { escapeXml } from './art/draw';
import { Manifest, ManifestConfig } from './protocol';

const field = ({
  key,
  type,
  title,
  options = [],
  default: value = '',
  required,
}: ManifestConfig): string => {
  const name = `name="${escapeXml(key)}"${required ? ' required' : ''}`;
  if (type === 'select')
    return `<label>${escapeXml(title ?? key)}<select ${name}>${options.map((one) => `<option${one === value ? ' selected' : ''}>${escapeXml(one)}</option>`).join('')}</select></label>`;
  if (type === 'checkbox')
    return `<label class="row"><input type="checkbox" ${name}>${escapeXml(title ?? key)}</label>`;
  return `<label>${escapeXml(title ?? key)}<input type="${type}" ${name} value="${escapeXml(value)}"></label>`;
};

/** Settings page. The one of the SDK loads fonts from the internet; this one needs nothing. */
export const configurePage = (manifest: Manifest): string => `<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>${escapeXml(manifest.name)}</title>
<style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#0d1016 url("${manifest.background}") center/cover;font:17px/1.5 system-ui;color:#fff}main{width:min(420px,88vw);padding:32px;border-radius:20px;background:#0d1016e6}img{width:72px}h1{margin:12px 0 4px}p{opacity:.8}label{display:grid;gap:6px;margin:18px 0}.row{grid-template-columns:auto 1fr;align-items:center}input,select{font:inherit;padding:10px;border-radius:8px;border:1px solid #fff4;background:#fff1;color:inherit}a{display:block;margin-top:24px;padding:13px;border-radius:10px;background:#ffcf73;color:#1a1205;text-align:center;font-weight:700;text-decoration:none}</style>
<main><img src="${manifest.logo}" alt=""><h1>${escapeXml(manifest.name)}</h1><p>${escapeXml(manifest.description)}</p>
<form>${(manifest.config ?? []).map(field).join('')}</form><a href="#">Install</a></main>
<script>const f=document.forms[0],a=document.querySelector('a');const u=()=>{const c=Object.fromEntries([...new FormData(f)].filter(([,v])=>v));a.href='stremio://'+location.host+(Object.keys(c).length?'/'+encodeURIComponent(JSON.stringify(c)):'')+'/manifest.json'};f.oninput=u;u()</script></html>`;
