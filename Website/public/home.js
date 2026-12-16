for (const media of document.querySelectorAll(".feature-media")) {
  const video = media.querySelector("video");
  const button = media.querySelector(".play");
  if (!video || !button) continue;
  const sync = () => {
    media.classList.toggle("playing", !video.paused);
    button.setAttribute("aria-pressed", String(!video.paused));
  };
  button.addEventListener("click", () => {
    if (video.paused) {
      for (const other of document.querySelectorAll(".feature-media video")) if (other !== video) other.pause();
      video.play().catch(() => {});
    } else {
      video.pause();
    }
  });
  video.addEventListener("play", sync);
  video.addEventListener("pause", sync);
  sync();
}

const tabs = [...document.querySelectorAll(".screen-tabs [role=tab]")];
const select = (tab, focus) => {
  for (const other of tabs) {
    const selected = other === tab;
    other.setAttribute("aria-selected", String(selected));
    other.tabIndex = selected ? 0 : -1;
    document.getElementById(other.getAttribute("aria-controls")).hidden = !selected;
  }
  if (focus) tab.focus();
};
for (const tab of tabs) {
  tab.addEventListener("click", () => select(tab, false));
  tab.addEventListener("keydown", (event) => {
    const index = tabs.indexOf(tab);
    const next = { ArrowRight: index + 1, ArrowLeft: index - 1, Home: 0, End: tabs.length - 1 }[event.key];
    if (next === undefined) return;
    event.preventDefault();
    select(tabs[(next + tabs.length) % tabs.length], true);
  });
}

const homeCityList = document.getElementById("city-list");
if (homeCityList && typeof ventusConnectCityList === "function") {
  let homeCity = ventusCityById("bariloche");
  let homeLoaded = false;
  const loadHomeCity = () => {
    homeLoaded = true;
    ventusShowCity(homeCity, { title: false });
  };
  ventusConnectCityList(homeCityList, (item) => {
    homeCity = item;
    loadHomeCity();
    if (window.matchMedia("(max-width: 52rem)").matches) document.getElementById("spot-title").scrollIntoView({ behavior: "smooth", block: "start" });
    return true;
  });
  if ("IntersectionObserver" in window) {
    const observer = new IntersectionObserver((entries) => {
      if (!entries.some((entry) => entry.isIntersecting)) return;
      observer.disconnect();
      if (!homeLoaded) loadHomeCity();
    }, { rootMargin: "300px" });
    observer.observe(document.getElementById("try"));
  } else {
    loadHomeCity();
  }
}

if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
  for (const promo of document.querySelectorAll(".promo-card video")) {
    promo.removeAttribute("autoplay");
    promo.pause();
  }
}
