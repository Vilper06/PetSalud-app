// Carnet publicado de PetSalud: lee carnets/{id} de Firestore (lectura pública por id) y lo muestra en el mismo
// orden que el PDF de la app. El botón "Descargar PDF" usa la impresión del navegador con hoja Carta (sin servidor).
// Versión del SDK fijada: si la cambias, cámbiala en las dos importaciones.
import { initializeApp } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-app.js";
import { getFirestore, doc, getDoc } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-firestore.js";

const ID_VALIDO = /^[A-Za-z0-9_-]{22,64}$/;
const PIE_LEGAL =
  "Documento informativo generado por PetSalud; no sustituye el certificado firmado por el médico veterinario " +
  "ni la constancia de vacunación antirrábica de la Secretaría de Salud. Las fechas de próxima dosis son " +
  "orientativas: confírmalas con tu veterinario.";
const ESPECIES = { PERRO: "Perro", GATO: "Gato" };
const SEXOS = { HEMBRA: "Hembra", MACHO: "Macho" };

const contenedor = document.getElementById("carnet");
const botonPdf = document.getElementById("descargar");

// --- Utilidades (todo el texto se pone con textContent: los datos del carnet nunca se interpretan como HTML) ---

function el(etiqueta, texto, clase) {
  const nodo = document.createElement(etiqueta);
  if (clase) nodo.className = clase;
  if (texto !== undefined && texto !== null) nodo.textContent = texto;
  return nodo;
}

const pad = (n) => String(n).padStart(2, "0");

/** Día epoch (como lo guarda la app) → "dd/mm/aaaa". */
function fechaDeDia(dia) {
  if (dia === null || dia === undefined) return "—";
  const d = new Date(dia * 86400000);
  return `${pad(d.getUTCDate())}/${pad(d.getUTCMonth() + 1)}/${d.getUTCFullYear()}`;
}

/** Edad como en la app: "2 años", "5 meses" o "Menos de 1 mes"; con "≈" si la fecha es aproximada. */
function edadDe(nacDia, hoyDia, aproximada) {
  const n = new Date(nacDia * 86400000);
  const h = new Date(hoyDia * 86400000);
  let meses = (h.getUTCFullYear() - n.getUTCFullYear()) * 12 + (h.getUTCMonth() - n.getUTCMonth());
  if (h.getUTCDate() < n.getUTCDate()) meses -= 1;
  if (meses < 0) return "Aún no nace";
  const anios = Math.floor(meses / 12);
  let base;
  if (anios >= 1) base = anios === 1 ? "1 año" : `${anios} años`;
  else if (meses >= 1) base = meses === 1 ? "1 mes" : `${meses} meses`;
  else base = "Menos de 1 mes";
  return aproximada ? `≈ ${base}` : base;
}

function mostrarMensaje(titulo, texto) {
  contenedor.replaceChildren();
  const caja = el("div", null, "estado");
  caja.append(el("h1", titulo), el("p", texto));
  contenedor.append(caja);
  botonPdf.hidden = true;
}

// --- Secciones (mismo orden que el PDF: nombre, datos, estado, tabla, pendientes, identificación, dueño, médico, pie) ---

function dato(etiqueta, valor) {
  const d = el("div", null, "dato");
  d.append(el("span", etiqueta), el("strong", valor || "—"));
  return d;
}

function seccion(titulo) {
  return el("h2", titulo);
}

function pintar(carnet) {
  const m = carnet.mascota;
  const hoja = el("article", null, "hoja");

  // 1. Encabezado pequeño y nombre en grande con su galleta.
  const cabecera = el("div", null, "cabecera-pequena");
  cabecera.append(el("span", "PETSALUD · CARNET DE VACUNACIÓN"), el("span", `Emitido el ${fechaDeDia(carnet.emitido)}`));
  const nombre = el("div", null, "nombre");
  nombre.append(el("div", (m.nombre || "?").charAt(0).toUpperCase(), "galleta"), el("h1", m.nombre));
  hoja.append(cabecera, nombre);

  // 2. Especie, raza, sexo y edad.
  const datos = el("div", null, "datos");
  datos.append(
    dato("Especie", ESPECIES[m.especie] || m.especie),
    dato("Raza", m.raza),
    dato("Sexo", SEXOS[m.sexo] || m.sexo),
    dato("Edad", edadDe(m.nacimiento, carnet.emitido, m.nacimientoAproximado)),
  );
  hoja.append(datos);

  // 4. Estado: aplicadas, pendientes y la próxima vacuna.
  hoja.append(seccion("Estado"));
  const proxima = (carnet.filas || []).filter((f) => f.proxima !== null && f.proxima !== undefined)
    .sort((a, b) => a.proxima - b.proxima)[0];
  const estadisticas = el("div", null, "estadisticas");
  const celda = (etiqueta, valor) => {
    const c = el("div", null, "estadistica");
    c.append(el("span", etiqueta), el("strong", valor));
    return c;
  };
  estadisticas.append(
    celda("Aplicadas", `${carnet.aplicadas} de ${carnet.total}`),
    celda("Pendientes", String(carnet.pendientes)),
    celda("Próxima", proxima ? `${proxima.vacuna} · ${fechaDeDia(proxima.proxima)}` : "—"),
  );
  hoja.append(estadisticas);

  // 5. Tabla de vacunas aplicadas: la antirrábica primero; dentro de cada vacuna, la más reciente primero.
  const filas = carnet.filas || [];
  const esRabia = (f) => String(f.vacunaId || "").endsWith("_rabia");
  const aplicadas = filas.filter((f) => f.fechaAplicacion !== null && f.fechaAplicacion !== undefined)
    .sort((a, b) => (esRabia(b) - esRabia(a)) || a.vacuna.localeCompare(b.vacuna) || b.fechaAplicacion - a.fechaAplicacion);
  hoja.append(seccion("Vacunas aplicadas"));
  if (aplicadas.length === 0) {
    hoja.append(el("p", "Aún no hay vacunas aplicadas registradas."));
  } else {
    const ultimas = new Set();
    aplicadas.forEach((f) => { if (!ultimas.has(f.vacuna)) { ultimas.add(f.vacuna); f.__ultima = true; } });
    const tabla = el("table");
    const cabeza = el("tr");
    ["Fecha", "Vacuna", "Dosis", "Lote", "Clínica", "Próxima¹", "MVZ²"].forEach((t) => cabeza.append(el("th", t)));
    tabla.append(el("thead"));
    tabla.querySelector("thead").append(cabeza);
    const cuerpo = el("tbody");
    aplicadas.forEach((f) => {
      const tr = el("tr");
      [
        fechaDeDia(f.fechaAplicacion),
        f.vacuna,
        f.dosis ?? "—",
        f.lote || "—",
        f.clinica || "—",
        f.__ultima && f.proxima !== null ? fechaDeDia(f.proxima) : "—",
        "",
      ].forEach((t) => tr.append(el("td", t)));
      cuerpo.append(tr);
    });
    tabla.append(cuerpo);
    // En el teléfono la tabla se desplaza de lado en vez de partir las palabras.
    const marco = el("div", null, "tabla-marco");
    marco.append(tabla);
    hoja.append(marco);
    hoja.append(el("p", "¹ Próxima (orientativa): solo en la aplicación más reciente de cada vacuna. ² Columna vacía para iniciales o etiqueta del biológico.", "nota-tabla"));
  }

  // Pendientes o por revisar.
  hoja.append(seccion("Pendientes o por revisar"));
  const pendientes = filas.filter((f) => f.estado === "PENDIENTE" || f.estado === "REQUIERE_REVISION");
  if (pendientes.length === 0) {
    hoja.append(el("p", "Ninguna por ahora."));
  } else {
    pendientes.forEach((f) => {
      const texto = f.estado === "REQUIERE_REVISION"
        ? "Requiere revisión: consulta con tu veterinario"
        : (f.proxima !== null && f.proxima !== undefined ? `Pendiente desde el ${fechaDeDia(f.proxima)}` : "Pendiente");
      hoja.append(el("p", `! ${f.vacuna} — ${texto}`, "pendiente"));
    });
  }

  // 6. Identificación: fecha de nacimiento, microchip, esterilizada y peso; color y señas a mano.
  hoja.append(seccion("Identificación"));
  const identificacion = el("div", null, "datos");
  identificacion.append(
    dato("Fecha de nacimiento", `${fechaDeDia(m.nacimiento)}${m.nacimientoAproximado ? " (aproximada)" : ""}`),
    dato("Microchip", m.microchip),
    dato("Esterilizada", m.esterilizada === true ? "Sí" : m.esterilizada === false ? "No" : "—"),
    dato("Peso", m.pesoKg !== null && m.pesoKg !== undefined ? `${m.pesoKg} kg` : "—"),
  );
  hoja.append(identificacion, el("div", "Color y señas particulares:", "linea-escribir"));

  // 7. Dueño (solo si el usuario lo incluyó al publicar).
  hoja.append(seccion("Dueño"));
  if (carnet.dueno) {
    const d = el("div", null, "datos");
    d.append(dato("Nombre", carnet.dueno.nombre), dato("Teléfono", carnet.dueno.telefono), dato("Correo", carnet.dueno.correo));
    hoja.append(d);
  } else {
    hoja.append(el("div", "Nombre:", "linea-escribir"), el("div", "Teléfono:", "linea-escribir"));
  }
  hoja.append(el("div", "Domicilio:", "linea-escribir"));

  // Para el médico veterinario: solo líneas para escribir a mano.
  hoja.append(seccion("Para el médico veterinario"));
  hoja.append(el("div", "Nombre del MVZ:", "linea-escribir"), el("div", "Cédula profesional:", "linea-escribir"));
  hoja.append(el("div", "Laboratorio y caducidad (última vacuna):", "linea-escribir"));
  hoja.append(el("div", "Vigencia indicada hasta:      Firma y sello:", "linea-escribir"));

  // 8. Pie: texto exacto de la plantilla.
  const pie = el("div", null, "pie");
  pie.append(el("p", PIE_LEGAL), el("p", `Esquema: ${carnet.fuente} · Emitido el ${fechaDeDia(carnet.emitido)}.`));
  hoja.append(pie);
  contenedor.replaceChildren(hoja);
  botonPdf.hidden = false;
}

// --- Arranque ---

async function arrancar() {
  // Sin decodificar: un id válido no lleva caracteres escapados, y así "%" mal formado no rompe la página.
  const coincidencia = location.pathname.match(/^\/c\/([^/]+)\/?$/);
  const id = coincidencia ? coincidencia[1] : "";
  if (!ID_VALIDO.test(id)) {
    return mostrarMensaje("Enlace no válido", "Revisa que el enlace esté completo. Pide a quien lo compartió que lo vuelva a enviar.");
  }
  const cfg = window.PETSALUD_FIREBASE_CONFIG;
  if (!cfg || !cfg.projectId || String(cfg.projectId).startsWith("REEMPLAZAR")) {
    return mostrarMensaje("Falta la configuración", "Copia config.ejemplo.js como config.js y pon los datos de tu proyecto (ver LEEME.md).");
  }
  try {
    const app = initializeApp(cfg);
    const bd = getFirestore(app);
    const instantanea = await getDoc(doc(bd, "carnets", id));
    if (!instantanea.exists()) {
      return mostrarMensaje("Este carnet no existe", "Puede que lo hayan retirado o que el enlace esté mal copiado.");
    }
    const datos = instantanea.data();
    const caduca = datos.caduca && typeof datos.caduca.toMillis === "function" ? datos.caduca.toMillis() : 0;
    if (Date.now() >= caduca) {
      return mostrarMensaje("Este carnet caducó", "Los carnets en línea duran 30 días. Pide a quien lo compartió que lo vuelva a enviar.");
    }
    document.title = `Carnet de ${datos.mascota.nombre} · PetSalud`;
    pintar(datos);
  } catch (error) {
    // Las reglas niegan la lectura de un carnet vencido.
    if (error && error.code === "permission-denied") {
      return mostrarMensaje("Este carnet caducó", "Los carnets en línea duran 30 días. Pide a quien lo compartió que lo vuelva a enviar.");
    }
    mostrarMensaje("No se pudo abrir el carnet", "Revisa tu conexión a internet e inténtalo de nuevo.");
  }
}

botonPdf.addEventListener("click", () => window.print());
arrancar();
