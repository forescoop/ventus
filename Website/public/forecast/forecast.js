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

const cityList = document.getElementById("city-list");
if (cityList) {
  ventusFillCityList(cityList, city ? city.id : null);
  ventusConnectCityList(cityList, (item, link) => {
    if (!(city || isPoint) || typeof history === "undefined" || !history.pushState) return false;
    if (link.getAttribute("aria-current") === "page") return true;
    history.pushState({ city: item.id }, "", link.href);
    ventusShowCity(item);
    document.getElementById("spot-title").scrollIntoView?.({ block: "nearest" });
    return true;
  });
}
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
