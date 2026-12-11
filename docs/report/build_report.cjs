// Builds docs/Report.pdf from docs/report/report.html.
//
// Needs Java, Graphviz (dot), PlantUML (https://plantuml.com/download) and Node with Playwright:
//   java -jar plantuml.jar -tsvg -o out docs/report/diagrams/*.puml
//   npm install playwright && npx playwright install chromium
//   node docs/report/build_report.cjs
const { chromium } = require('playwright');
const { pathToFileURL } = require('node:url');
const path = require('node:path');

const here = __dirname;
const out = path.resolve(here, '..', 'Report.pdf');

(async () => {
const browser = await chromium.launch();
const page = await browser.newPage();
await page.goto(pathToFileURL(path.join(here, 'report.html')).href, { waitUntil: 'networkidle' });
await page.pdf({
  path: out,
  format: 'A4',
  preferCSSPageSize: true,
  printBackground: true,
  displayHeaderFooter: true,
  headerTemplate: '<span></span>',
  footerTemplate: `<div style="width:100%; font-size:7.5pt; color:#7a8496; font-family:Arial, sans-serif;
      padding:0 18mm; display:flex; justify-content:space-between;">
      <span>Playtest Manager · Final report</span>
      <span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>`,
});
await browser.close();
console.log('Wrote ' + out);
})();
