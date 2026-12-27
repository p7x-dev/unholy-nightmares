const grid = document.querySelector("#showcase-grid");
const status = document.querySelector("#showcase-status");
const filters = [...document.querySelectorAll("[data-filter]")];
let cards = [];

const humanize = name => name.replace(/\.png$/i, "").replace(/^(dimension|habitat|dungeon|structure|boss)-/, "")
  .split(/[-_]/).map(word => word ? word[0].toUpperCase() + word.slice(1) : "").join(" ");

fetch("assets/screenshots/showcase/manifest.json")
  .then(response => { if (!response.ok) throw new Error("gallery manifest unavailable"); return response.json(); })
  .then(items => {
    cards = items.map(item => {
      const card = document.createElement("figure");
      card.className = `showcase-card ${item.category}`;
      card.dataset.category = item.category;
      const img = document.createElement("img");
      img.src = `assets/screenshots/showcase/${item.file}`;
      img.alt = item.title || humanize(item.file);
      img.loading = "lazy";
      const caption = document.createElement("figcaption");
      const title = document.createElement("strong");
      title.textContent = item.title || humanize(item.file);
      const kind = document.createElement("span");
      kind.textContent = item.label || item.category;
      caption.append(title, kind);
      card.append(img, caption);
      grid.append(card);
      return card;
    });
    status.textContent = `${cards.length} изображений`;
  })
  .catch(() => { status.textContent = "Галерея загружается — скриншоты появятся после завершения игрового прогона."; });

filters.forEach(button => button.addEventListener("click", () => {
  const selected = button.dataset.filter;
  filters.forEach(item => item.classList.toggle("active", item === button));
  cards.forEach(card => { card.hidden = selected !== "all" && card.dataset.category !== selected; });
  status.textContent = `${cards.filter(card => !card.hidden).length} изображений`;
}));
