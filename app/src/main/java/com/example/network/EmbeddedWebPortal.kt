package com.example.network

/**
 * 100% offline, zero-CDN, Uyghur RTL web portal served by UchqurHttpServer.
 * Allows iOS (iPhone), Windows, macOS, and Linux browsers on the same Wi-Fi/Hotspot
 * to download/upload files, join the group chat, and download the Uchqur APK with 0 mobile data.
 */
object EmbeddedWebPortal {

    fun escapeHtml(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    fun renderHtml(deviceName: String, groupName: String, apkSizeLabel: String, apkSha256: String): String {
        val safeDevice = escapeHtml(deviceName)
        val safeGroup = escapeHtml(groupName)
        val safeSize = escapeHtml(apkSizeLabel)
        val safeHash = escapeHtml(apkSha256.take(24))
        return """<!DOCTYPE html>
<html lang="ug" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>ئۇچقۇر — UyghurAI تورسىز ھۆججەت ئالماشتۇرۇش</title>
<style>
:root{--sky:#0088CC;--lapis:#0B2545;--gold:#E5A93C;--crimson:#C83755;--bg:#F4F8FB;--card:#FFFFFF;--text:#102236;--muted:#526A80;--border:#D8E6F0;}
@media(prefers-color-scheme:dark){:root{--bg:#0A1626;--card:#12243B;--text:#F1F7FC;--muted:#9FB7CC;--border:#233D5E;}}
*{box-sizing:border-box;font-family:"UKIJ Tuz","Alkatip Tor","Microsoft Uighur","Noto Naskh Arabic",system-ui,sans-serif;}
body{margin:0;background:var(--bg);color:var(--text);line-height:1.6;}
.pattern-bar{height:10px;background:repeating-linear-gradient(135deg,var(--sky) 0 14px,var(--gold) 14px 20px,var(--crimson) 20px 28px,var(--lapis) 28px 36px);}
header{background:linear-gradient(135deg,var(--lapis),var(--sky));color:#fff;padding:24px 18px;text-align:center;}
header h1{margin:0 0 6px;font-size:1.8rem;}
header p{margin:0;opacity:.92;font-size:.95rem;}
.badge{display:inline-block;margin-top:10px;padding:4px 12px;border-radius:999px;background:rgba(255,255,255,.18);font-size:.82rem;}
main{max-width:860px;margin:18px auto;padding:0 14px 40px;display:grid;gap:16px;}
.card{background:var(--card);border:1px solid var(--border);border-radius:16px;padding:18px;box-shadow:0 6px 20px rgba(0,30,60,.06);}
.card h2{margin:0 0 12px;font-size:1.15rem;color:var(--sky);display:flex;align-items:center;justify-content:space-between;}
.btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;background:var(--sky);color:#fff;border:none;border-radius:12px;padding:10px 18px;font-size:.95rem;cursor:pointer;text-decoration:none;min-height:44px;}
.btn:hover{filter:brightness(1.06);}
.btn-gold{background:var(--gold);color:#142230;font-weight:700;}
.list{display:flex;flex-direction:column;gap:10px;}
.row{display:flex;justify-content:space-between;align-items:center;gap:10px;padding:10px 12px;border-radius:12px;border:1px solid var(--border);}
.meta{font-size:.8rem;color:var(--muted);word-break:break-all;}
.chat-box{max-height:260px;overflow-y:auto;display:flex;flex-direction:column;gap:8px;padding:8px;border:1px solid var(--border);border-radius:12px;margin-bottom:10px;}
.msg{padding:8px 12px;border-radius:12px;background:rgba(0,136,204,.1);}
.msg strong{color:var(--sky);}
.form-row{display:flex;gap:8px;flex-wrap:wrap;}
input[type=text]{flex:1;min-width:140px;padding:10px 12px;border-radius:10px;border:1px solid var(--border);background:var(--bg);color:var(--text);font-size:.95rem;}
.progress{height:8px;border-radius:999px;background:var(--border);overflow:hidden;margin-top:10px;display:none;}
.progress-fill{height:100%;width:0;background:linear-gradient(90deg,var(--sky),var(--gold));transition:width .15s;}
footer{text-align:center;font-size:.82rem;color:var(--muted);padding:18px 12px 32px;}
</style>
</head>
<body>
<div class="pattern-bar"></div>
<header>
  <h1>ئۇچقۇر • $safeDevice</h1>
  <p>گۇرۇپپا: $safeGroup — %100 تورسىز، 0 ئېقىم، يۇقىرى سۈرئەتلىك ھۆججەت ئالماشتۇرۇش</p>
  <span class="badge">Android • iOS • Windows • macOS</span>
</header>
<main>
  <section class="card">
    <h2>بۇ ئۈسكۈنىگە ھۆججەت يوللاش (Upload)</h2>
    <div class="form-row">
      <input id="fileInput" type="file" multiple>
      <button class="btn" onclick="uploadFiles()">ھۆججەت يوللاش</button>
    </div>
    <div class="progress" id="progWrap"><div class="progress-fill" id="progFill"></div></div>
    <p id="uploadStatus" class="meta"></p>
  </section>

  <section class="card">
    <h2>ھەمبەھىرلەنگەن ھۆججەتلەر <button class="btn" style="padding:6px 12px;min-height:36px" onclick="loadInfo()">يېڭىلاش</button></h2>
    <div id="fileList" class="list"><p class="meta">يۈكلىنىۋاتىدۇ…</p></div>
  </section>

  <section class="card">
    <h2>تورسىز گۇرۇپپا پاراڭلىشىش</h2>
    <div id="chatBox" class="chat-box"></div>
    <div class="form-row">
      <input id="senderName" type="text" placeholder="ئىسمىڭىز (مەسىلەن: كومپيۇتېر)" value="تور كۆرگۈچ">
      <input id="chatInput" type="text" placeholder="ئۇچۇر يېزىڭ…">
      <button class="btn" onclick="sendChat()">يوللاش</button>
    </div>
  </section>

  <section class="card">
    <h2>«ئۇچقۇر» ئەپىنى 0 ئېقىم بىلەن چۈشۈرۈش</h2>
    <p class="meta">ھەجىمى: $safeSize • SHA-256: <code>$safeHash…</code></p>
    <a class="btn btn-gold" href="/download/uchqur.apk">ئۇچقۇر APK نى چۈشۈرۈش</a>
  </section>
</main>
<footer>UyghurAI گۇرۇپپىسى • شەرقىي تۈركىستانلىقلار ئۈچۈن پاكىز ۋە %100 تورسىز قۇرال • v1.0.0</footer>
<script>
function escapeText(s){var d=document.createElement('div');d.textContent=s||'';return d.innerHTML;}
async function loadInfo(){
  try{
    var r=await fetch('/api/info');
    var data=await r.json();
    var box=document.getElementById('fileList');
    box.innerHTML='';
    if(!data.files||data.files.length===0){
      box.innerHTML='<p class="meta">ھازىرچە ھەمبەھىرلەنگەن ھۆججەت يوق.</p>';
      return;
    }
    data.files.forEach(function(f){
      var row=document.createElement('div');row.className='row';
      var info=document.createElement('div');
      var title=document.createElement('div');title.textContent=f.name;
      var meta=document.createElement('div');meta.className='meta';
      meta.textContent=f.sizeLabel+' • SHA-256: '+(f.sha256||'').slice(0,12);
      info.appendChild(title);info.appendChild(meta);
      var a=document.createElement('a');a.className='btn';a.href='/api/files/'+encodeURIComponent(f.id);
      a.textContent='چۈشۈرۈش';
      row.appendChild(info);row.appendChild(a);box.appendChild(row);
    });
  }catch(e){}
}
async function uploadFiles(){
  var inp=document.getElementById('fileInput');
  if(!inp.files||inp.files.length===0){document.getElementById('uploadStatus').textContent='ئالدى بىلەن ھۆججەت تاللاڭ.';return;}
  var prog=document.getElementById('progWrap'),fill=document.getElementById('progFill'),st=document.getElementById('uploadStatus');
  prog.style.display='block';
  for(var i=0;i<inp.files.length;i++){
    var file=inp.files[i];
    fill.style.width='15%';
    st.textContent=file.name+' يوللىنىۋاتىدۇ…';
    var resp=await fetch('/api/upload',{method:'POST',headers:{'X-Filename':encodeURIComponent(file.name),'X-Peer-Name':encodeURIComponent(document.getElementById('senderName').value||'تور كۆرگۈچ')},body:file});
    fill.style.width='100%';
    st.textContent=resp.ok?(file.name+' مۇۋەپپەقىيەتلىك يوللاندى!'):'يوللاش مەغلۇپ بولدى.';
  }
  loadInfo();
}
async function loadChat(){
  try{
    var r=await fetch('/api/chat');
    var msgs=await r.json();
    var box=document.getElementById('chatBox');
    box.innerHTML='';
    msgs.forEach(function(m){
      var d=document.createElement('div');d.className='msg';
      var strong=document.createElement('strong');strong.textContent=(m.sender||'ئۈسكۈنە')+': ';
      var span=document.createElement('span');span.textContent=m.content||'';
      d.appendChild(strong);d.appendChild(span);box.appendChild(d);
    });
    box.scrollTop=box.scrollHeight;
  }catch(e){}
}
async function sendChat(){
  var inp=document.getElementById('chatInput');
  var txt=inp.value.trim();if(!txt)return;
  var sender=document.getElementById('senderName').value.trim()||'تور كۆرگۈچ';
  await fetch('/api/chat',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({sender:sender,content:txt})});
  inp.value='';
  loadChat();
}
loadInfo();loadChat();setInterval(loadChat,3000);
</script>
</body>
</html>"""
    }
}
