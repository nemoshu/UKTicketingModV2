document.documentElement.classList.add("manual-js");

const contents = document.getElementById("contents");
const contentsBody = document.getElementById("toc-body");
const contentsToggle = document.getElementById("toc-toggle");
const search = document.getElementById("manual-search");
const searchStatus = document.getElementById("search-status");
const searchData = JSON.parse(document.getElementById("manual-search-data").textContent);
const searchResults = document.getElementById("search-results");
const searchNavigation = document.getElementById("search-navigation");
const searchPosition = document.getElementById("search-position");
const previousResult = document.getElementById("previous-result");
const nextResult = document.getElementById("next-result");
const tocLinks = document.getElementById("toc-links");
const sections = Array.from(document.querySelectorAll(".manual-section"));
const links = Array.from(document.querySelectorAll(".toc-links a"));
const narrowViewport = window.matchMedia("(max-width: 46rem)");
let currentResults = [];
let currentResultIndex = -1;

function setContentsExpanded(expanded) {
  contents.classList.toggle("toc-expanded", expanded);
  contentsToggle.setAttribute("aria-expanded", String(expanded));
  contentsToggle.textContent = expanded ? "Hide contents" : "Contents";
}

function resetContentsForViewport(event) {
  setContentsExpanded(!event.matches);
}

function matchingSnippet(text, query) {
  const matchAt = text.toLocaleLowerCase().indexOf(query.toLocaleLowerCase());
  const start = Math.max(0, matchAt - 45);
  const end = Math.min(text.length, matchAt + query.length + 75);
  return `${start > 0 ? "..." : ""}${text.slice(start, end)}${end < text.length ? "..." : ""}`;
}

function appendHighlightedText(parent, text, query) {
  const lowerText = text.toLocaleLowerCase();
  const lowerQuery = query.toLocaleLowerCase();
  let cursor = 0;
  let matchAt = lowerText.indexOf(lowerQuery);
  while (matchAt >= 0) {
    parent.append(document.createTextNode(text.slice(cursor, matchAt)));
    const mark = document.createElement("mark");
    mark.textContent = text.slice(matchAt, matchAt + query.length);
    parent.append(mark);
    cursor = matchAt + query.length;
    matchAt = lowerText.indexOf(lowerQuery, cursor);
  }
  parent.append(document.createTextNode(text.slice(cursor)));
}

function updateResultPosition() {
  const hasResults = currentResults.length > 0;
  searchPosition.textContent = hasResults ? `${currentResultIndex + 1} of ${currentResults.length}` : "0 of 0";
  previousResult.disabled = !hasResults || currentResultIndex <= 0;
  nextResult.disabled = !hasResults || currentResultIndex >= currentResults.length - 1;
  Array.from(searchResults.querySelectorAll("a")).forEach((link, index) => {
    link.toggleAttribute("aria-current", index === currentResultIndex);
  });
}

function activateResult(index) {
  if (index < 0 || index >= currentResults.length) return;
  currentResultIndex = index;
  const result = currentResults[index];
  const section = document.getElementById(result.id);
  section.hidden = false;
  history.replaceState(null, "", `#${result.id}`);
  section.scrollIntoView({ block: "start" });
  document.getElementById(result.headingId).focus();
  updateResultPosition();
}

function renderSearchResults(query) {
  searchResults.replaceChildren();
  currentResults.forEach((result, index) => {
    const item = document.createElement("li");
    const link = document.createElement("a");
    link.href = `#${result.id}`;
    const heading = document.createElement("strong");
    appendHighlightedText(heading, result.title, query);
    const snippet = document.createElement("span");
    appendHighlightedText(snippet, matchingSnippet(result.text, query), query);
    link.append(heading, snippet);
    link.addEventListener("click", (event) => {
      event.preventDefault();
      activateResult(index);
    });
    link.addEventListener("keydown", (event) => {
      if (event.key === "Enter") {
        event.preventDefault();
        activateResult(index);
      }
    });
    item.append(link);
    searchResults.append(item);
  });
}

function updateSearch() {
  const query = search.value.trim();
  const normalisedQuery = query.toLocaleLowerCase();
  currentResults = query
    ? searchData.filter((entry) => `${entry.title} ${entry.text}`.toLocaleLowerCase().includes(normalisedQuery))
    : [];
  currentResultIndex = currentResults.length > 0 ? 0 : -1;

  sections.forEach((section) => {
    section.hidden = query && !currentResults.some((result) => result.id === section.id);
  });
  tocLinks.hidden = Boolean(query);
  searchResults.hidden = !query;
  searchNavigation.hidden = !query;
  if (query) renderSearchResults(query);
  else searchResults.replaceChildren();

  searchStatus.textContent = query
    ? `${currentResults.length} ${currentResults.length === 1 ? "result" : "results"} found`
    : "";
  updateResultPosition();
}

function markCurrentSection(sectionId) {
  links.forEach((link) => {
    if (link.hash === `#${sectionId}`) {
      link.setAttribute("aria-current", "true");
    } else {
      link.removeAttribute("aria-current");
    }
  });
}

contentsToggle.addEventListener("click", () => {
  setContentsExpanded(!contents.classList.contains("toc-expanded"));
});
search.addEventListener("input", updateSearch);
search.addEventListener("keydown", (event) => {
  if (event.key === "ArrowDown" && currentResults.length > 0) {
    event.preventDefault();
    searchResults.querySelector("a").focus();
  } else if (event.key === "Enter" && currentResults.length > 0) {
    event.preventDefault();
    activateResult(0);
  } else if (event.key === "Escape" && search.value) {
    search.value = "";
    updateSearch();
  }
});
previousResult.addEventListener("click", () => activateResult(currentResultIndex - 1));
nextResult.addEventListener("click", () => activateResult(currentResultIndex + 1));
links.forEach((link) => {
  link.addEventListener("click", () => {
    if (narrowViewport.matches) setContentsExpanded(false);
  });
});
narrowViewport.addEventListener("change", resetContentsForViewport);
resetContentsForViewport(narrowViewport);

const sectionObserver = new IntersectionObserver(
  (entries) => {
    const visible = entries
      .filter((entry) => entry.isIntersecting && !entry.target.hidden)
      .sort((left, right) => left.boundingClientRect.top - right.boundingClientRect.top);
    if (visible.length > 0) markCurrentSection(visible[0].target.id);
  },
  { rootMargin: "-10% 0px -75% 0px" }
);
sections.forEach((section) => sectionObserver.observe(section));
