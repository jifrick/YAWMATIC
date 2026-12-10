const fs = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
const groups = [
  [
    "business",
    "Business & everyday tools"
  ],
  [
    "events",
    "Event tools"
  ],
  [
    "developer",
    "Developer tools"
  ]
];
const catalog = JSON.parse(fs.readFileSync(path.join(root, "data", "products.json"), "utf8"));

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[character]);
}

function renderVisual(product) {
  if (product.image) {
    return `<div class="product-visual product-visual--image" aria-hidden="true">
      <img src="${escapeHtml(product.image)}" alt="" loading="lazy" decoding="async">
    </div>`;
  }
  const items = product.visual.map((item) => `<span>${escapeHtml(item)}</span>`).join("");
  return `<div class="product-visual product-visual--${escapeHtml(product.id)}" aria-hidden="true">
      <div class="product-visual__sample">${items}</div>
    </div>`;
}

function renderCard(product, compact = false) {
  const name = escapeHtml(product.name);
  const href = escapeHtml(product.href);
  const label = escapeHtml(product.label);
  const description = escapeHtml(product.description);
  return `<li class="product-card${compact ? " product-card--compact" : ""}"${compact ? "" : ` id="${escapeHtml(product.id)}"`}>
    <a class="product-card__link" href="${href}">
      ${compact ? "" : `${renderVisual(product)}
      `}<div class="product-card__body">
        <h3>${name}</h3>
        <p>${description}</p>
        <span class="product-card__action">${label}</span>
      </div>
    </a>
  </li>`;
}

function replaceRegion(html, name, markup) {
  const start = `<!-- products:${name}:start -->`;
  const end = `<!-- products:${name}:end -->`;
  const beginAt = html.indexOf(start);
  const endAt = html.indexOf(end);
  if (beginAt === -1 || endAt <= beginAt) throw new Error(`Missing product region ${name}`);
  return `${html.slice(0, beginAt + start.length)}\n${markup}\n    ${html.slice(endAt)}`;
}

function renderCatalog(catalog, groups, homepage, directory) {
  const groupIds = new Set(groups.map(([id]) => id));
  const ids = new Set();
  for (const product of catalog) {
    if (!/^[a-z0-9-]+$/.test(product.id) || ids.has(product.id) || !groupIds.has(product.category)) {
      throw new Error(`Invalid product record ${product.id}`);
    }
    const url = new URL(product.href, "https://yawmatic.online");
    if (url.protocol !== "https:" || !product.name || !product.description || !product.label) {
      throw new Error(`Invalid product content ${product.id}`);
    }
    ids.add(product.id);
  }
  const featured = catalog.filter((product) => product.featured);
  const sections = groups.map(([id, title]) => {
    const products = catalog.filter((product) => product.category === id);
    if (!products.length) return "";
    return `    <section class="products-group" id="${id}" aria-labelledby="${id}-title">
      <h2 id="${id}-title">${escapeHtml(title)}</h2>
      <ul class="products-grid" role="list">
${products.map((product) => renderCard(product)).join("\n")}
      </ul>
    </section>`;
  }).filter(Boolean).join("\n");
  return {
    homepage: replaceRegion(homepage, "featured", featured.map((product) => renderCard(product, true)).join("\n")),
    directory: replaceRegion(directory, "directory", sections)
  };
}

const homepagePath = path.join(root, "index.html");
const directoryPath = path.join(root, "products.html");
const pages = renderCatalog(
  catalog,
  groups,
  fs.readFileSync(homepagePath, "utf8"),
  fs.readFileSync(directoryPath, "utf8")
);
fs.writeFileSync(homepagePath, pages.homepage);
fs.writeFileSync(directoryPath, pages.directory);
