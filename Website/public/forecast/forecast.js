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

const cityForm = document.getElementById("city-form");
if (cityForm) {
  ventusFillCitySelect(cityForm.querySelector("select"), city ? city.id : "bariloche");
  ventusConnectCityPicker(cityForm);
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

function ventusHour(isoLocal) {
  const [date, time] = String(isoLocal).split("T");
  if (!date || !time) return "";
  const [year, month, day] = date.split("-").map(Number);
  const [hour, minute] = time.split(":").map(Number);
  return new Intl.DateTimeFormat(document.documentElement.lang || "en", { hour: "numeric", minute: "2-digit", timeZone: "UTC" }).format(new Date(Date.UTC(year, month - 1, day, hour, minute)));
}

function ventusForecastURL(lat, lon) {
  const fields = "temperature_2m,weather_code,wind_speed_10m,wind_gusts_10m,wind_direction_10m,precipitation";
  return "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
    "&current=" + fields + ",apparent_temperature&hourly=" + fields +
    "&forecast_hours=12&timezone=auto&wind_speed_unit=kmh";
}

function ventusShowForecast(data) {
  const current = data.current || {};
  const hourly = data.hourly || {};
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
  const body = document.getElementById("hours");
  body.replaceChildren();
  (hourly.time || []).forEach((time, index) => {
    const row = document.createElement("tr");
    const value = (key) => (hourly[key] || [])[index];
    const direction = value("wind_direction_10m");
    const wind = ventusNumber(value("wind_speed_10m"), 0);
    const cells = [
      ventusHour(time),
      ventusNumber(value("temperature_2m"), 0),
      wind ? wind + " " + ventusCompass(direction) : "",
      ventusNumber(value("wind_gusts_10m"), 0),
      ventusNumber(value("precipitation"), 1)
    ];
    cells.forEach((text, column) => {
      const cell = document.createElement(column === 0 ? "th" : "td");
      if (column === 0) cell.scope = "row";
      if (column === 2 && wind && Number.isFinite(direction)) {
        const icon = document.createElement("span");
        icon.className = "wind-arrow";
        icon.setAttribute("aria-hidden", "true");
        icon.textContent = "↓";
        icon.style.transform = "rotate(" + direction + "deg)";
        cell.append(icon, " ");
      }
      cell.append(text);
      row.append(cell);
    });
    body.append(row);
  });
  document.getElementById("forecast-status").hidden = true;
  document.getElementById("spot-forecast").hidden = false;
}

function ventusLoadForecast(lat, lon) {
  const status = document.getElementById("forecast-status");
  if (!status || typeof fetch !== "function") return;
  status.hidden = false;
  fetch(ventusForecastURL(lat, lon))
    .then((response) => {
      if (!response.ok) throw new Error(String(response.status));
      return response.json();
    })
    .then(ventusShowForecast)
    .catch(() => {
      status.textContent = translate("The forecast isn't available right now. Try again later.");
    });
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
    link.textContent = item.name;
    if (item.id === selectedId) link.setAttribute("aria-current", "page");
    groups.get(item.region).append(link);
  }
}

const cityGroups = document.getElementById("city-groups");
if (cityGroups) ventusFillCityGroups(cityGroups, city ? city.id : null);
if (city) ventusLoadForecast(city.latitude, city.longitude);
else if (isPoint) ventusLoadForecast(latitude, longitude);
