// ===== Configuración =====
// Alias para donaciones (transferencia). Si queda vacío, la sección de donación no se muestra.
const ALIAS = "matias5036";

// ===== Menú y pestañas =====
const ORDER = ["inicio", "instalar", "primeros", "zonas", "uso", "comunidad", "copia", "ayuda", "faq", "novedades", "apoyar"];
const NAMES = {
  inicio: "Inicio", instalar: "Cómo instalarla", primeros: "Primeros pasos", zonas: "Marcar mis zonas",
  uso: "Usarla al trabajar", comunidad: "Mapas de la comunidad", copia: "Copia de seguridad",
  ayuda: "Si algo no funciona", faq: "Preguntas frecuentes", novedades: "Novedades", apoyar: "Apoyá a Centinela"
};
const drawer = document.getElementById("drawer");
const shade = document.getElementById("shade");
function menu(open) { drawer.classList.toggle("open", open); shade.classList.toggle("open", open); }
document.getElementById("burger").onclick = () => menu(true);
shade.onclick = () => menu(false);

if (!ALIAS) {
  const i = ORDER.indexOf("apoyar");
  ORDER.splice(i, 1);
  document.getElementById("navDon").style.display = "none";
} else {
  document.getElementById("alias").textContent = ALIAS;
  document.getElementById("copyAlias").onclick = () => {
    const done = () => {
      const t = document.getElementById("toast");
      t.classList.add("on");
      setTimeout(() => t.classList.remove("on"), 2200);
    };
    if (navigator.clipboard) navigator.clipboard.writeText(ALIAS).then(done, () => fallback());
    else fallback();
    function fallback() {
      const ta = document.createElement("textarea");
      ta.value = ALIAS; document.body.appendChild(ta); ta.select();
      try { document.execCommand("copy"); done(); } catch (e) { }
      ta.remove();
    }
  };
}

// Enlaces viejos (#como, #primeros, etc.) siguen funcionando
const ALIASES = { como: "inicio", "": "inicio" };

function show() {
  let id = location.hash.replace("#", "");
  id = ALIASES[id] !== undefined ? ALIASES[id] : id;
  if (!ORDER.includes(id)) id = "inicio";
  document.querySelectorAll(".tab").forEach(t => t.classList.toggle("on", t.id === "t-" + id));
  drawer.querySelectorAll("a").forEach(a => a.classList.toggle("on", a.getAttribute("href") === "#" + id));
  document.querySelectorAll("video").forEach(v => v.pause());
  const i = ORDER.indexOf(id);
  const prev = ORDER[i - 1], next = ORDER[i + 1];
  document.getElementById("next").innerHTML =
    (prev ? `<a href="#${prev}"><small>← Anterior</small>${NAMES[prev]}</a>` : "<span></span>") +
    (next ? `<a class="r" href="#${next}"><small>Siguiente →</small>${NAMES[next]}</a>` : "");
  const g = document.querySelector("#t-" + id + " .guide");
  if (g) g.start(0);
  menu(false);
  window.scrollTo({ top: 0 });
  document.title = (id === "inicio" ? "" : NAMES[id] + " · ") + "Centinela · Alertas de zonas peligrosas para conductores";
}
window.addEventListener("hashchange", show);

// ===== Piezas para dibujar las pantallas =====
const SB = `<div class="sb"><span>12:30</span><span>▾ 4G ▮</span></div>`;
const tap = (x, y, d = 0) => `<div class="tap" style="left:${x}%;top:${y}%;animation-delay:${d}s"></div>`;
const browser = inner => `<div class="lightbg" style="height:100%">${SB}<div class="urlbar">🔒 viking-game-studio.github.io/Centinela</div>${inner}</div>`;
const settings = (title, rows) => `<div class="lightbg" style="height:100%">${SB}<div class="set"><div class="ttl">${title}</div>${rows}</div></div>`;
const cen = inner => `<div class="cen">${SB}<div class="cbar"><span class="m">☰</span>CENTINELA</div>${inner}</div>`;
const sw = (on = false) => `<span class="sw${on ? " on" : ""}"></span>`;
const dlg = (t, p, acts, light = false) => `<div class="dim"></div><div class="dlg">${t ? `<b>${t}</b>` : ""}<p>${p}</p><div class="acts">${acts}</div></div>`;
const menuScene = hl => cen(`<div class="ccard"><b>Vigilancia</b></div>`) +
  `<div class="mnu">` + ["🏠 Inicio", "🗺 Mapa de zonas", "👥 Mapas de la comunidad", "📍 Mis zonas y copia", "🕘 Historial", "🔔 Cómo te aviso", "🎨 Colores", "ℹ Acerca de"]
    .map(x => `<div class="${x.includes(hl) ? "hl" : ""}">${x}</div>`).join("") + `</div>`;
function mapBase(extra = "") {
  return `<div style="height:100%;background:#e8e4da">${SB}<div class="map">
  <div class="st" style="left:0;right:0;top:22%;height:8px"></div><div class="st" style="left:0;right:0;top:58%;height:10px"></div>
  <div class="st" style="top:0;bottom:0;left:30%;width:8px"></div><div class="st" style="top:0;bottom:0;left:70%;width:10px"></div>
  <div style="position:absolute;left:36%;top:30%;width:30%;height:24%;background:#c8e6c9;border-radius:6px"></div>
  ${extra}</div></div>`;
}
const POLY = `<svg viewBox="0 0 220 420" style="position:absolute;inset:0;width:100%;height:100%">
  <polygon points="60,110 160,95 175,215 75,235" fill="rgba(239,68,68,.3)" stroke="#ef4444" stroke-width="3"
    stroke-dasharray="460" stroke-dashoffset="460"><animate attributeName="stroke-dashoffset" values="460;0;0" keyTimes="0;.6;1" dur="3.5s" repeatCount="indefinite"/>
    <animate attributeName="fill-opacity" values="0;0;1;1" keyTimes="0;.55;.7;1" dur="3.5s" repeatCount="indefinite"/></polygon>
  ${[[60, 110, 0], [160, 95, .5], [175, 215, 1], [75, 235, 1.5]].map(([x, y, d]) =>
  `<circle cx="${x}" cy="${y}" r="6" fill="#ef4444" stroke="#fff" stroke-width="2" opacity="0"><animate attributeName="opacity" values="0;0;1;1" keyTimes="0;${(d / 3.5).toFixed(2)};${((d + .1) / 3.5).toFixed(2)};1" dur="3.5s" repeatCount="indefinite"/></circle>`).join("")}
</svg>`;
const ride = (from, to) => `<div class="ride"><b>Moto · $4.850</b><small style="display:block;opacity:.6;font-size:9px">4 min (1,2 km)</small>
  <div class="a"><i></i>${from}</div><div class="a"><i class="sq"></i>${to}</div><div class="ok">Aceptar</div></div>`;
const driverBg = `<div style="height:100%;background:#dcdcdc">${SB}<div class="map" style="background:#d9dde3"><div class="st" style="left:0;right:0;top:40%;height:9px"></div><div class="st" style="top:0;bottom:0;left:45%;width:9px"></div></div></div>`;

// ===== Guías =====
const GUIDES = {
  instalar: [
    { t: "Descargá el archivo", p: "Desde el celular, entrá a esta página y tocá el botón violeta <b>“Descargar para Android”</b>.",
      s: "Se descarga un archivo llamado <b>Centinela.apk</b>.",
      v: () => browser(`<div class="pg"><img class="lg" src="favicon.png"><b style="font-size:15px;letter-spacing:.1em">CENTINELA</b><br><span class="pbtn">⬇ Descargar para Android</span></div>`) + tap(50, 46) },
    { t: "Aceptá el aviso de descarga", p: "Si el celular dice que el archivo <b>“puede dañar tu dispositivo”</b>, tocá <b>“Descargar de todos modos”</b>.",
      s: "Ese aviso aparece con cualquier app que no viene de Play Store. Es normal.",
      v: () => browser(`<div class="pg"><img class="lg" src="favicon.png"></div>`) + dlg("¿Querés conservar Centinela.apk?", "Este tipo de archivo puede dañar tu dispositivo.", `<span>Cancelar</span><span class="hl">Descargar de todos modos</span>`) + tap(70, 58, .4) },
    { t: "Abrí el archivo", p: "Cuando termine, tocá <b>“Abrir”</b> en el aviso. Si no lo ves, buscalo en la carpeta <b>Descargas</b>.",
      v: () => browser(`<div class="pg"><img class="lg" src="favicon.png"></div>`) + `<div class="notif"><div class="ic">⬇</div><div>Descarga completa<small>Centinela.apk · 44 MB</small></div><b style="margin-left:auto;color:#7c3aed">Abrir</b></div>` + tap(84, 10.5, .3) },
    { t: "Permití instalar desde esa fuente", p: "Android te avisa que por seguridad no deja instalar. Tocá <b>“Ajustes”</b>, activá <b>“Permitir desde esta fuente”</b> y volvé atrás.",
      s: "Si descargaste con Chrome, la fuente que aparece es <b>Chrome</b>.",
      v: () => settings("Instalar apps desconocidas", `<div class="row"><div>Chrome<small>Navegador</small></div></div><div class="row"><div>Permitir desde esta fuente</div>${sw()}</div>`) + tap(86, 25, .2) },
    { t: "Tocá “Instalar”", p: "Si aparece Google Play Protect, tocá <b>“Más detalles”</b> y después <b>“Instalar de todos modos”</b>.",
      v: () => settings("", "") + dlg("Centinela", "¿Querés instalar esta app?", `<span>Cancelar</span><span class="hl">Instalar</span>`) + tap(80, 58, .4) },
    { t: "¡Listo! Abrí Centinela", p: "Tocá <b>“Abrir”</b>. Ya tenés la app. Seguí con <b>Primeros pasos</b>.",
      v: () => `<div class="cen" style="background:linear-gradient(180deg,#2b1747,#0f0a17)">${SB}<div class="big"><img src="favicon.png" style="width:90px"></div><div style="text-align:center;margin-top:10px;font-weight:800;letter-spacing:.1em">CENTINELA</div><div style="text-align:center;opacity:.7;margin-top:4px">App instalada</div></div>` },
  ],
  primeros: [
    { t: "Tocá los botones de “Para que funcione”", p: "En <b>Inicio</b> hay una tarjeta con los permisos que faltan. Tocá cada botón y aceptá.",
      s: "<b>Avisos</b> para mostrarte la alerta · <b>Cartel sobre otras apps</b> para verlo encima de Uber o DiDi · <b>Ubicación</b> para el reporte rápido.",
      v: () => cen(`<div class="ccard"><b>⚠ Para que funcione</b><small>Faltan permisos</small><div class="cbtn">Permitir avisos</div><div class="cbtn o">Permitir cartel sobre otras apps</div><div class="cbtn o">Permitir ubicación</div></div>`) + tap(50, 42) },
    { t: "Activá el cartel sobre otras apps", p: "Se abre una lista: buscá <b>Centinela</b> y activá <b>“Mostrar sobre otras apps”</b>.",
      v: () => settings("Mostrar sobre otras apps", `<div class="row"><div>Centinela</div></div><div class="row"><div>Permitir mostrar sobre otras apps</div>${sw()}</div>`) + tap(86, 25, .2) },
    { t: "Si un permiso está gris", p: "Ajustes del celular → Apps → Centinela → tocá los <b>tres puntitos ⋮</b> arriba a la derecha → <b>“Permitir ajustes restringidos”</b>.",
      v: () => settings("Info de la app", `<div class="row"><div><b>Centinela</b><small>Versión 5.1</small></div><b style="font-size:16px">⋮</b></div><div class="row">Notificaciones</div><div class="row">Permisos</div>`) + `<div class="dlg" style="top:30%;left:auto;right:10px;width:62%;padding:10px"><p style="font-size:10px;opacity:1">Permitir ajustes restringidos</p></div>` + tap(70, 30, .5) },
    { t: "Sacale la restricción de batería", p: "Ajustes del celular → Apps → Centinela → Batería → <b>“Sin restricciones”</b>.",
      s: "Si no, Android puede cerrarla sola mientras trabajás.",
      v: () => settings("Uso de batería", `<div class="row"><div><b>Sin restricciones</b><small>Recomendado para Centinela</small></div><span style="width:16px;height:16px;border-radius:50%;border:5px solid #7c3aed"></span></div><div class="row"><div>Optimizada</div><span style="width:16px;height:16px;border-radius:50%;border:2px solid #999"></span></div><div class="row"><div>Restringida</div><span style="width:16px;height:16px;border-radius:50%;border:2px solid #999"></span></div>`) + tap(88, 18) },
    { t: "Activá la vigilancia", p: "En <b>Inicio</b> tocá <b>“Activar vigilancia”</b>. Android pregunta si querés compartir la pantalla: tocá <b>“Iniciar ahora”</b>.",
      s: "Centinela solo lee la pantalla para encontrar la tarjeta del viaje. No graba ni guarda imágenes.",
      v: () => cen(`<div class="ccard"><b>Vigilancia</b><small>Apagada</small><div class="cbtn">Activar vigilancia</div></div>`) + dlg("¿Iniciar grabación o transmisión con Centinela?", "Centinela tendrá acceso a lo que se muestre en pantalla.", `<span>Cancelar</span><span class="hl">Iniciar ahora</span>`) + tap(78, 58, .4) },
    { t: "Probá cómo avisa", p: "Menú <b>☰</b> → <b>“Cómo te aviso”</b> → <b>“Probar la alerta”</b>. Vas a ver el cartel y escuchar el aviso.",
      v: () => driverBg + `<div class="alert">⚠ PELIGRO · Zona de prueba<small>Esto es una prueba de la alerta</small></div>` },
  ],
  zonas: [
    { t: "Abrí el mapa de zonas", p: "Tocá el menú <b>☰</b> (arriba a la izquierda) y elegí <b>“Mapa de zonas”</b>.",
      v: () => menuScene("Mapa de zonas") + tap(30, 23, .5) },
    { t: "Rodeá el lugar con puntos", p: "Tocá el mapa para ir poniendo puntos alrededor del lugar, como si lo rodearas con una línea. Con <b>3 o más puntos</b> ya forma una zona.",
      s: "Podés mover un punto arrastrándolo, o borrar el último si te equivocaste.",
      v: () => mapBase(POLY) },
    { t: "Guardala con nombre y nivel", p: "Tocá <b>Guardar</b>, ponele un nombre y elegí qué tan peligrosa es.",
      s: "También podés elegir un <b>horario</b>: por ejemplo, que avise solo de noche.",
      v: () => mapBase(POLY) + `<div class="dlg" style="top:64%"><b>Nueva zona</b><p style="background:#3a3443;padding:6px;border-radius:8px;opacity:1"><span class="typing">Barrio Los Aromos</span></p>
        <div class="lvl"><span style="color:#facc15;border-color:#facc15">Atención</span><span style="color:#fb923c;border-color:#fb923c">Precaución</span><span style="color:#fff;background:#ef4444;border-color:#ef4444">Peligro</span></div><div class="acts"><span class="hl">Guardar</span></div></div>` },
    { t: "O agregá un barrio entero", p: "En el mapa tocá <b>“Agregar localidad o barrio completo”</b>, escribí el nombre y se marca solo, sin dibujar.",
      v: () => mapBase(`<div style="position:absolute;left:10px;right:10px;top:10px;background:#fff;color:#222;border-radius:12px;padding:9px;font-size:11px;box-shadow:0 4px 12px rgba(0,0,0,.2)">🔍 <span class="typing">Villa de Mayo</span></div>
        <svg viewBox="0 0 220 420" style="position:absolute;inset:0;width:100%;height:100%"><path d="M40,140 L120,110 L190,150 L180,270 L90,290 L35,230 Z" fill="rgba(251,146,60,.3)" stroke="#fb923c" stroke-width="3"><animate attributeName="opacity" values="0;0;1;1" keyTimes="0;.6;.7;1" dur="3s" repeatCount="indefinite"/></path></svg>`) },
  ],
  uso: [
    { t: "Antes de conectarte, activá la vigilancia", p: "Abrí Centinela y tocá <b>“Activar vigilancia”</b>. Después aceptá <b>“Iniciar ahora”</b>.",
      v: () => cen(`<div class="ccard"><b>Vigilancia</b><small>Apagada</small><div class="cbtn">Activar vigilancia</div></div><div class="ccard"><b>Reporte rápido</b><div class="chips"><span>🚨 Robo</span><span>🌑 Oscura</span><span>⚠ Conflictiva</span></div></div>`) + tap(50, 24) },
    { t: "Trabajá normal en Uber o DiDi", p: "Centinela queda funcionando por detrás. No hace falta que la tengas abierta.",
      v: () => driverBg + `<div class="notif" style="animation:none"><div class="ic">🛡</div><div>Centinela está vigilando<small>Te aviso si un viaje cae en tus zonas</small></div></div>` },
    { t: "Si un viaje va a una zona, te avisa", p: "Suena un aviso, vibra y aparece un cartel del color de la zona <b>antes de que aceptes</b>. Si no pasa nada, el viaje está fuera de tus zonas.",
      v: () => driverBg + ride("Av. Siempre Viva 742, Centro", "Calle 12 1500, Los Aromos") + `<div class="alert">⚠ PELIGRO · Destino en “Los Aromos”<small>Calle 12 1500</small></div>` },
    { t: "Reporte rápido de un lugar feo", p: "Si estás en un lugar peligroso, tocá el <b>botón flotante</b> de la bandera y elegí <b>Robo</b>, <b>Oscura</b> o <b>Conflictiva</b>. Queda marcado donde estás.",
      v: () => driverBg + `<div class="fab">🚩</div>` + `<div class="dlg" style="top:62%"><b>¿Qué pasa acá?</b><div class="chips"><span>🚨 Robo</span><span>🌑 Oscura</span><span>⚠ Conflictiva</span></div></div>` + tap(87, 75) },
    { t: "Al terminar, detenela", p: "Abrí Centinela y tocá <b>“Detener vigilancia”</b> para ahorrar batería.",
      v: () => cen(`<div class="ccard"><b>Vigilancia</b><small style="color:#4ade80">● Activa</small><div class="cbtn o">Detener vigilancia</div></div>`) + tap(50, 24) },
  ],
  comunidad: [
    { t: "Abrí los mapas de la comunidad", p: "Menú <b>☰</b> → <b>“Mapas de la comunidad”</b>.",
      v: () => menuScene("comunidad") + tap(35, 28, .5) },
    { t: "Elegí un mapa", p: "Los <b>más votados</b> salen primero. También podés ordenarlos <b>cerca de mí</b>. Leé la descripción para saber qué zonas tiene.",
      v: () => cen(`<div class="chips" style="margin:4px 10px"><span style="background:rgba(168,85,247,.35)">👍 Más votados</span><span>📍 Cerca de mí</span></div>
        <div class="ccard"><b>Zona Oeste completa</b><small>📍 Moreno, Merlo y Paso del Rey</small><div class="chips"><span>👍 128</span><span>14 zonas</span></div></div>
        <div class="ccard"><b>Noches en La Matanza</b><small>📍 San Justo y alrededores</small><div class="chips"><span>👍 76</span><span>9 zonas</span></div></div>
        <div class="ccard"><b>Sur del conurbano</b><small>📍 Quilmes y Florencio Varela</small><div class="chips"><span>👍 41</span><span>11 zonas</span></div></div>`) + tap(50, 26) },
    { t: "Descargalo", p: "Mirá el dibujo de las zonas y tocá <b>“Descargar y agregar a mis zonas”</b>. Se suman a las tuyas.",
      s: "Después podés editarlas a tu gusto, como cualquier zona propia.",
      v: () => cen(`<div class="ccard"><b>Zona Oeste completa</b><div style="height:110px;margin-top:6px;border-radius:10px;background:#0d0b12;position:relative;overflow:hidden">
        <svg viewBox="0 0 200 110" style="width:100%;height:100%"><polygon points="20,20 70,15 80,60 30,70" fill="rgba(239,68,68,.35)" stroke="#ef4444" stroke-width="2"/><polygon points="100,40 150,30 170,80 110,90" fill="rgba(251,146,60,.35)" stroke="#fb923c" stroke-width="2"/><polygon points="160,10 190,15 185,40 155,35" fill="rgba(250,204,21,.35)" stroke="#facc15" stroke-width="2"/></svg></div>
        <div class="cbtn">Descargar y agregar a mis zonas</div><div class="cbtn o">👍 Me gusta</div></div>`) + tap(50, 63) },
    { t: "Votá o reportá", p: "Si el mapa te sirvió, dale <b>👍 Me gusta</b> para que otros lo encuentren. Si está mal, tocá <b>⚠ Reportar</b>.",
      v: () => cen(`<div class="ccard"><b>Zona Oeste completa</b><small>👍 128</small><div class="cbtn o">👍 Me gusta</div><div class="cbtn o" style="color:#facc15;border-color:#facc15">⚠ Reportar este mapa</div></div>`) + tap(50, 31) },
    { t: "Compartí tu mapa", p: "Tocá <b>“Subir mi mapa”</b>, ponele nombre, la zona que cubre y una descripción. Tu mapa queda público.",
      s: "No se suben tus notas ni tu ubicación: solo el dibujo de tus zonas.",
      v: () => cen(`<div class="ccard"><b>Subir mi mapa</b><p style="margin-top:6px;padding:6px;border-radius:8px;background:rgba(255,255,255,.08)"><span class="typing">Zona Norte noche</span></p><p style="margin-top:6px;padding:6px;border-radius:8px;background:rgba(255,255,255,.08);opacity:.6">Zona que cubre…</p><p style="margin-top:6px;padding:6px;border-radius:8px;background:rgba(255,255,255,.08);opacity:.6;height:40px">Contá qué zonas marcaste…</p><div class="cbtn">Subir</div></div>`) },
    { t: "Apagá o quitá un mapa", p: "En <b>“Mis zonas y copia”</b> aparecen los mapas descargados. Con el interruptor lo apagás, y con 🗑 lo quitás.",
      v: () => cen(`<div class="ccard"><b>Mapas descargados</b><div class="row" style="padding:8px 0"><div>Zona Oeste completa<small>14 zonas</small></div><span class="sw on"></span></div><div class="row" style="padding:8px 0;border:0"><div>Noches en La Matanza<small>9 zonas</small></div><span class="sw" style="animation-direction:reverse"></span></div></div>`) },
  ],
  copia: [
    { t: "Guardá una copia", p: "Menú <b>☰</b> → <b>“Mis zonas y copia”</b> → <b>“Guardar copia de seguridad”</b>. Elegí dónde guardarla (por ejemplo Google Drive).",
      s: "Hacelo de vez en cuando, sobre todo después de marcar zonas nuevas.",
      v: () => cen(`<div class="ccard"><b>Mis zonas peligrosas</b><div class="chips"><span>Los Aromos</span><span>Vía muerta</span><span>Barrio Norte</span></div><div class="cbtn">Dibujar o editar zonas</div><div class="cbtn o">💾 Guardar copia de seguridad</div><div class="cbtn o">Restaurar copia</div></div>`) + tap(50, 47) },
    { t: "En el celular nuevo, restaurala", p: "Instalá Centinela, andá a <b>“Mis zonas y copia”</b> → <b>“Restaurar copia”</b> y elegí el archivo <b>centinela.zones</b>.",
      v: () => settings("Elegir archivo", `<div class="row"><div>📄 centinela.zones<small>Drive · hace 2 días</small></div></div><div class="row"><div>📄 foto_123.jpg</div></div>`) + tap(30, 16) },
    { t: "¡Tus zonas vuelven!", p: "Quedan todas como estaban, con sus niveles y horarios.",
      v: () => cen(`<div class="big">✅</div><div style="text-align:center;font-weight:800;margin-top:8px">Copia restaurada</div><div style="text-align:center;opacity:.7">12 zonas recuperadas</div>`) },
  ],
};

// ===== Motor del paso a paso =====
document.querySelectorAll(".guide").forEach(box => {
  const steps = GUIDES[box.dataset.guide];
  box.innerHTML = `<div class="phone"><div class="scr"></div></div><div class="ctrl"><div class="n"></div><h3></h3><p class="pp"></p><p class="sm"></p><div class="dots"></div><div class="btns"><button class="b">← Anterior</button><button class="p">Siguiente →</button></div></div>`;
  const scr = box.querySelector(".scr"), n = box.querySelector(".n"), h = box.querySelector("h3"),
    pp = box.querySelector(".pp"), sm = box.querySelector(".sm"), dots = box.querySelector(".dots"),
    [bPrev, bNext] = box.querySelectorAll("button");
  let cur = 0;
  dots.innerHTML = steps.map((_, i) => `<i data-i="${i}"></i>`).join("");
  function go(i) {
    cur = Math.max(0, Math.min(steps.length - 1, i));
    const st = steps[cur];
    scr.innerHTML = st.v();
    n.textContent = `PASO ${cur + 1} DE ${steps.length}`;
    h.textContent = st.t;
    pp.innerHTML = st.p;
    sm.innerHTML = st.s || "";
    sm.style.display = st.s ? "" : "none";
    dots.querySelectorAll("i").forEach((d, k) => d.classList.toggle("on", k === cur));
    bPrev.disabled = cur === 0;
    bNext.textContent = cur === steps.length - 1 ? "Volver al inicio ↺" : "Siguiente →";
  }
  bPrev.onclick = () => go(cur - 1);
  bNext.onclick = () => go(cur === steps.length - 1 ? 0 : cur + 1);
  dots.onclick = e => { if (e.target.dataset.i) go(+e.target.dataset.i); };
  box.start = go;
});

show();
