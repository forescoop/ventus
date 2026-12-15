const params = new URLSearchParams(location.search);
const parts = location.pathname.split("/").filter(Boolean);
const hasPoint = parts.length === 1 && (params.has("lat") || params.has("lon"));
const coordinateValue = (name) => {
  const value = params.get(name)?.trim() || "";
  return /^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?$/i.test(value) ? Number(value) : NaN;
};
const latitude = coordinateValue("lat");
const longitude = coordinateValue("lon");
const isPoint = hasPoint && Number.isFinite(latitude) && Number.isFinite(longitude) && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
const segment = (parts[1] ?? params.get("city") ?? "bariloche").toLowerCase();
const city = !hasPoint && parts.length <= 2 ? ventusCityById(segment) : null;
const translate = typeof ventusTranslate === "function" ? ventusTranslate : (text) => text;

if (city) {
  document.getElementById("spot-title").textContent = city.name;
  document.getElementById("spot-region").textContent = typeof ventusRegion === "function" ? ventusRegion(city.region) : city.region;
  document.title = translate("{city} forecast — Ventus").replace("{city}", city.name);
} else if (isPoint) {
  const label = latitude.toFixed(4) + ", " + longitude.toFixed(4);
  document.getElementById("spot-title").textContent = label;
  document.title = translate("{city} forecast — Ventus").replace("{city}", label);
} else {
  document.getElementById("spot-title").textContent = translate("Page not found");
  document.querySelector(".lede").textContent = translate("This page doesn't exist. It may have moved, or the link may be mistyped.");
  document.title = translate("Page not found — Ventus");
  document.querySelector('meta[name="apple-itunes-app"]')?.remove();
}

const WEATHER = [
  [[0], "Clear sky"], [[1], "Mainly clear"], [[2], "Partly cloudy"], [[3], "Overcast"],
  [[45, 48], "Fog"], [[51, 53, 55, 56, 57], "Drizzle"], [[61, 63, 65, 66, 67], "Rain"],
  [[71, 73, 75, 77], "Snow"], [[80, 81, 82], "Rain showers"], [[85, 86], "Snow showers"], [[95, 96, 99], "Thunderstorm"]
];
const COMPASS = ["N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"];

function ventusWeatherText(code) {
  const match = WEATHER.find(([codes]) => codes.includes(code));
  return match ? translate(match[1]) : "";
}

function ventusCompass(degrees) {
  return Number.isFinite(degrees) ? COMPASS[Math.round((((degrees % 360) + 360) % 360) / 22.5) % 16] : "";
}

function ventusNumber(value, digits) {
  if (typeof value !== "number" || !Number.isFinite(value)) return "";
  return new Intl.NumberFormat(document.documentElement.lang || "en", { maximumFractionDigits: digits, minimumFractionDigits: digits }).format(value);
}

const GRID_FIELDS = "temperature_2m,apparent_temperature,wind_speed_10m,wind_gusts_10m,wind_direction_10m,freezing_level_height,cloud_cover,precipitation,pressure_msl,relative_humidity_2m,is_day";
const GRID_STEP = 3;
const GRID_ROWS = [
  { label: "Wind speed (km/h)", key: "wind_speed_10m", color: (v) => "rgba(100, 210, 255, " + Math.min(v / 80, 1) * 0.55 + ")" },
  { label: "Wind gusts (km/h)", key: "wind_gusts_10m", color: (v) => "rgba(102, 212, 207, " + Math.min(v / 100, 1) * 0.65 + ")" },
  { label: "Wind direction", key: "wind_direction_10m", arrow: true },
  { label: "Temperature (°C)", key: "temperature_2m", color: (v) => "rgba(255, 214, 10, " + (0.08 + Math.min(Math.max((v + 10) / 40, 0), 1) * 0.62) + ")" },
  { label: "Real temperature (°C)", key: "apparent_temperature", color: (v) => "rgba(255, 214, 10, " + (0.08 + Math.min(Math.max((v + 10) / 40, 0), 1) * 0.62) + ")" },
  { label: "0° isotherm (m)", key: "freezing_level_height" },
  { label: "Cloud cover (%)", key: "cloud_cover", color: (v) => "rgba(142, 142, 147, " + Math.min(v / 100, 1) * 0.65 + ")" },
  { label: "Precip. (mm/1h)", key: "precipitation", digits: 1, hideZero: true, color: (v) => "rgba(10, 132, 255, " + Math.min(v / 5, 1) * 0.5 + ")" },
  { label: "Pressure (hPa)", key: "pressure_msl" },
  { label: "Humidity (%)", key: "relative_humidity_2m", color: (v) => "rgba(255, 214, 10, " + Math.min(v / 100, 1) * 0.4 + ")" }
];

function ventusArrow(fromDegrees) {
  const arrows = ["↑", "↗", "→", "↘", "↓", "↙", "←", "↖"];
  const toward = (((fromDegrees + 180) % 360) + 360) % 360;
  return arrows[Math.floor((toward + 22.5) / 45) % arrows.length];
}

function ventusLocalParts(isoLocal) {
  const [date, time] = String(isoLocal).split("T");
  if (!date || !time) return null;
  const [year, month, day] = date.split("-").map(Number);
  const [hour, minute] = time.split(":").map(Number);
  return { date, hour, value: new Date(Date.UTC(year, month - 1, day, hour, minute)) };
}

function ventusGridColumns(hourly, currentTime) {
  const times = hourly.time || [];
  const now = ventusLocalParts(currentTime);
  const columns = [];
  times.forEach((time, index) => {
    const parts = ventusLocalParts(time);
    if (!parts || parts.hour % GRID_STEP !== 0) return;
    if (now && parts.value.getTime() + GRID_STEP * 3600000 <= now.value.getTime()) return;
    columns.push({ index, parts });
  });
  return columns;
}

function ventusForecastURL(lat, lon) {
  const fields = "temperature_2m,weather_code,wind_speed_10m,wind_gusts_10m,wind_direction_10m,precipitation";
  return "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
    "&current=" + fields + ",apparent_temperature&hourly=" + GRID_FIELDS +
    "&forecast_days=7&timezone=auto&wind_speed_unit=kmh";
}

function ventusShowGrid(hourly, currentTime) {
  const language = document.documentElement.lang || "en";
  const dayFormat = new Intl.DateTimeFormat(language, { weekday: "short", day: "numeric", timeZone: "UTC" });
  const hourFormat = new Intl.DateTimeFormat(language, { hour: "numeric", timeZone: "UTC" });
  const columns = ventusGridColumns(hourly, currentTime);
  const head = document.getElementById("grid-head");
  const body = document.getElementById("grid-body");
  head.replaceChildren();
  body.replaceChildren();
  const dayRow = document.createElement("tr");
  const hourRow = document.createElement("tr");
  const corner = document.createElement("td");
  corner.rowSpan = 2;
  dayRow.append(corner);
  let lastDay = null;
  let dayCell = null;
  columns.forEach(({ index, parts }) => {
    const night = (hourly.is_day || [])[index] === 0;
    if (parts.date !== lastDay) {
      dayCell = document.createElement("th");
      dayCell.scope = "colgroup";
      dayCell.colSpan = 0;
      dayCell.className = "day-start";
      const dayParts = dayFormat.formatToParts(parts.value);
      const weekday = dayParts.find((part) => part.type === "weekday")?.value || "";
      const dayNumber = dayParts.find((part) => part.type === "day")?.value || "";
      dayCell.textContent = (weekday.charAt(0).toUpperCase() + weekday.slice(1)).replace(/\.$/, "") + " " + dayNumber;
      dayRow.append(dayCell);
      lastDay = parts.date;
    }
    dayCell.colSpan += 1;
    const cell = document.createElement("th");
    cell.scope = "col";
    cell.textContent = hourFormat.format(parts.value);
    if (night) cell.classList.add("night");
    if (dayCell.colSpan === 1) cell.classList.add("day-start");
    hourRow.append(cell);
  });
  head.append(dayRow, hourRow);
  for (const row of GRID_ROWS) {
    const values = hourly[row.key] || [];
    const line = document.createElement("tr");
    const label = document.createElement("th");
    label.scope = "row";
    label.textContent = translate(row.label);
    line.append(label);
    columns.forEach(({ index }, position) => {
      const cell = document.createElement("td");
      const value = values[index];
      if ((hourly.is_day || [])[index] === 0) cell.classList.add("night");
      if (position === 0 || hourRow.children[position].classList.contains("day-start")) cell.classList.add("day-start");
      if (typeof value === "number" && Number.isFinite(value)) {
        if (row.arrow) {
          cell.textContent = ventusArrow(value);
          cell.title = ventusCompass(value);
          cell.classList.add("arrow");
        } else if (!(row.hideZero && value === 0)) {
          cell.textContent = ventusNumber(value, row.digits || 0);
        }
        if (row.color && !(row.hideZero && value === 0)) cell.style.backgroundColor = row.color(value);
      }
      line.append(cell);
    });
    body.append(line);
  }
}

function ventusShowForecast(data) {
  const current = data.current || {};
  const set = (id, text) => { document.getElementById(id).textContent = text; };
  const temp = ventusNumber(current.temperature_2m, 0);
  set("now-temp", temp ? temp + "°" : "");
  set("now-condition", ventusWeatherText(current.weather_code));
  const feels = ventusNumber(current.apparent_temperature, 0);
  set("now-feels", feels ? feels + "°" : "");
  const arrow = document.getElementById("now-arrow");
  if (Number.isFinite(current.wind_direction_10m)) arrow.style.transform = "rotate(" + current.wind_direction_10m + "deg)";
  else arrow.hidden = true;
  const wind = ventusNumber(current.wind_speed_10m, 0);
  set("now-wind", wind ? wind + " km/h " + ventusCompass(current.wind_direction_10m) : "");
  const gusts = ventusNumber(current.wind_gusts_10m, 0);
  set("now-gusts", gusts ? gusts + " km/h" : "");
  const rain = ventusNumber(current.precipitation, 1);
  set("now-rain", rain ? rain + " mm" : "");
  set("zone", data.timezone_abbreviation ? "(" + data.timezone_abbreviation + ")" : "");
  ventusShowGrid(data.hourly || {}, current.time);
  document.getElementById("forecast-status").hidden = true;
  document.getElementById("spot-forecast").hidden = false;
}

let ventusForecastRequest = 0;

function ventusLoadForecast(lat, lon) {
  const status = document.getElementById("forecast-status");
  if (!status || typeof fetch !== "function") return;
  const request = ++ventusForecastRequest;
  status.textContent = translate("Loading forecast…");
  status.hidden = false;
  document.getElementById("spot-forecast").hidden = true;
  fetch(ventusForecastURL(lat, lon))
    .then((response) => {
      if (!response.ok) throw new Error(String(response.status));
      return response.json();
    })
    .then((data) => {
      if (request === ventusForecastRequest) ventusShowForecast(data);
    })
    .catch(() => {
      if (request === ventusForecastRequest) status.textContent = translate("The forecast isn't available right now. Try again later.");
    });
}

function ventusShowCity(item) {
  document.getElementById("spot-title").textContent = item.name;
  document.getElementById("spot-region").textContent = typeof ventusRegion === "function" ? ventusRegion(item.region) : item.region;
  document.title = translate("{city} forecast — Ventus").replace("{city}", item.name);
  document.querySelectorAll("#city-groups a").forEach((link) => {
    if (link.dataset.city === item.id) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  });
  ventusLoadForecast(item.latitude, item.longitude);
}

function ventusFillCityGroups(container, selectedId) {
  const groups = new Map();
  for (const item of VENTUS_CITIES) {
    if (!groups.has(item.region)) {
      const group = document.createElement("div");
      const title = document.createElement("h3");
      title.textContent = typeof ventusRegion === "function" ? ventusRegion(item.region) : item.region;
      const links = document.createElement("p");
      group.append(title, links);
      container.append(group);
      groups.set(item.region, links);
    }
    const link = document.createElement("a");
    link.href = ventusCityPath(item);
    link.dataset.city = item.id;
    link.textContent = item.name;
    if (item.id === selectedId) link.setAttribute("aria-current", "page");
    groups.get(item.region).append(link);
  }
  container.addEventListener("click", (event) => {
    const link = event.target.closest("a[data-city]");
    if (!link || event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    const item = ventusCityById(link.dataset.city);
    if (!item || !(city || isPoint) || typeof history === "undefined" || !history.pushState) return;
    event.preventDefault();
    if (link.getAttribute("aria-current") === "page") return;
    history.pushState({ city: item.id }, "", link.href);
    ventusShowCity(item);
    document.getElementById("spot-title").scrollIntoView?.({ block: "nearest" });
  });
}

const cityGroups = document.getElementById("city-groups");
if (cityGroups) ventusFillCityGroups(cityGroups, city ? city.id : null);
if (city) ventusLoadForecast(city.latitude, city.longitude);
else if (isPoint) ventusLoadForecast(latitude, longitude);

if (typeof window !== "undefined" && window.addEventListener) {
  window.addEventListener("popstate", () => {
    const path = location.pathname.split("/").filter(Boolean);
    const query = new URLSearchParams(location.search);
    const id = path.length === 2 ? path[1] : path.length === 1 && !query.has("lat") && !query.has("lon") ? query.get("city") || "bariloche" : null;
    const item = id ? ventusCityById(id.toLowerCase()) : null;
    if (item) ventusShowCity(item);
    else location.reload();
  });
}
