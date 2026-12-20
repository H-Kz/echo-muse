// Default conversation captions, added to any dashboard page that does not define its own
// window.onEchoCaption({userText, museText, speaking, active, status}).
(function () {
  "use strict";
  if (typeof window.onEchoCaption === "function") return;
  const style = document.createElement("style");
  style.textContent = `
    @font-face { font-family:"Noto Sans JP"; font-weight:100 900; src:url("file:///android_asset/dashboard/fonts/NotoSansJP.ttf"); }
    #echo-caption { position:fixed; left:0; top:0; width:52vw; height:100vh; z-index:1000;
      
      padding:calc(var(--safe-top, 3.4vh) + .6vh) 2vw var(--safe-bottom, 29vh) calc(var(--safe-left, 1.7vw) + 1.3vw); display:flex; flex-direction:column; gap:1.6vh; box-sizing:border-box;
      color:#fff; font-family:"Noto Sans JP",sans-serif; pointer-events:none;
      background:linear-gradient(90deg, rgba(5,10,20,.66) 0%, rgba(5,10,20,.5) 70%, rgba(5,10,20,0) 100%);
      opacity:0; transition:opacity .6s ease; }
    #echo-caption.solid { background:#0b1220; }
    #echo-caption .status { flex:none; font-size:3.4vh; line-height:1.4; font-weight:500; color:#9af4e3; min-height:1.4em; }
    #echo-caption .turn { display:flex; flex-direction:column; min-height:0; }
    #echo-caption .turn.empty { display:none; }
    #echo-caption .who { flex:none; font-size:2.9vh; line-height:1.4; font-weight:700; letter-spacing:.08em; }
    #echo-caption .user .who { color:#ffd38a; }
    #echo-caption .muse .who { color:#9af4e3; }
    /* Anchored to the bottom, so long text always shows its newest whole lines. */
    #echo-caption .words { display:flex; flex-direction:column; justify-content:flex-end;
      overflow:hidden; line-height:1.45; white-space:pre-wrap;
      overflow-wrap:anywhere; text-shadow:0 1px 8px rgba(0,0,0,.7); }
    #echo-caption .user .words { font-size:4.4vh; max-height:2.9em; color:#ffeccb; }
    #echo-caption .muse .words { font-size:5.2vh; max-height:7.25em; font-weight:500; }
    body.night #echo-caption { filter:brightness(.6); }
    /* Night mode fades in, so the screen never flashes. */
    #scrim { transition:filter 3s linear; }
    #bg { transition:filter 3s linear, background-image 1.5s ease; }
    #wrap { transition:opacity .6s ease, filter 3s linear; }
    body.echo-talking #wrap { opacity:0; }
    body.echo-talking #echo-caption { opacity:1; }`;
  document.head.appendChild(style);
  const panel = document.createElement("div");
  panel.id = "echo-caption";
  if (!document.getElementById("wrap")) panel.className = "solid";
  panel.innerHTML = '<div class="status"></div>' +
    '<div class="turn user empty"><div class="who">あなた</div><div class="words"></div></div>' +
    '<div class="turn muse empty"><div class="who">Muse</div><div class="words"></div></div>';
  document.body.appendChild(panel);
  const show = (kind, text) => {
    const turn = panel.querySelector("." + kind);
    const words = turn.querySelector(".words");
    if (words.textContent !== text) words.textContent = text;
    turn.classList.toggle("empty", !text);
  };
  window.onEchoCaption = function (c) {
    document.body.classList.toggle("echo-talking", !!c.active);
    if (!c.active) return;   // keep the last words while the panel fades out
    panel.querySelector(".status").textContent = c.status || "";
    show("user", c.userText || "");
    show("muse", c.museText || "");
  };
})();
