const webCityList = document.getElementById("city-list");
if (webCityList && typeof ventusConnectCityList === "function") {
  ventusConnectCityList(webCityList, (item) => {
    ventusShowCity(item, { title: false });
    if (window.matchMedia("(max-width: 52rem)").matches) document.getElementById("spot-title").scrollIntoView({ behavior: "smooth", block: "start" });
    return true;
  });
  ventusShowCity(ventusCityById("bariloche"), { title: false });
}
