// Step 1 of the card catalogue build (.mts: ESM, for top-level await): load TCGdex's TypeScript card files and write them as raw JSON.
//
// Run by scripts/build_catalogue.py, which pins and sparse-checks out tcgdex/cards-database first:
//
//     npx --yes tsx@4.23.15 scripts/dump_tcgdex.mts <checkout> <out.json> <serie folder>...
//
// TCGdex's card files use value-style type imports (`import { Card } from "../../../interfaces"`),
// which Node 22's own type stripping can't load; tsx (esbuild) drops type-only imports.
// Nothing is filtered or renamed here: build_catalogue.py decides what goes into the app.

import { readdirSync, statSync, writeFileSync, mkdirSync } from "node:fs"
import { dirname, join, resolve } from "node:path"
import { pathToFileURL } from "node:url"

const [checkout, out, ...serieFolders] = process.argv.slice(2)
if (!checkout || !out || serieFolders.length === 0) {
	console.error("usage: dump_tcgdex.mts <checkout> <out.json> <serie folder>...")
	process.exit(2)
}

const data = resolve(checkout, "data")

async function load(file: string): Promise<any> {
	const mod = await import(pathToFileURL(file).href)
	// The card files load as CommonJS (no package.json), so the default export can arrive wrapped
	// once more. Cards have a `name`, sets and series an `id`.
	let value = mod.default
	while (value && typeof value === "object" && "default" in value && !("name" in value) && !("id" in value)) {
		value = value.default
	}
	return value
}

// A set file's `serie` and a card file's `set` are the imported objects; keep only their IDs.
function setFields(set: any) {
	const { serie, ...rest } = set
	return { ...rest, serie: serie?.id }
}

const series: any[] = []
const sets: any[] = []
const cards: any[] = []

for (const folder of serieFolders) {
	const serie = await load(join(data, `${folder}.ts`))
	series.push({ ...serie, folder })
	const serieDir = join(data, folder)
	for (const entry of readdirSync(serieDir).sort()) {
		if (!entry.endsWith(".ts")) continue
		const setName = entry.slice(0, -3)
		const set = await load(join(serieDir, entry))
		const setDir = join(serieDir, setName)
		const cardFiles = statSync(setDir, { throwIfNoEntry: false })?.isDirectory()
			? readdirSync(setDir).filter((f) => f.endsWith(".ts")).sort()
			: []
		sets.push({ ...setFields(set), folder: `${folder}/${setName}`, cardFiles: cardFiles.length })
		for (const file of cardFiles) {
			const card = await load(join(setDir, file))
			const { set: cardSet, ...rest } = card
			// TCGdex's compiler: the card's local ID is its file name, its ID `${set.id}-${localId}`.
			cards.push({ ...rest, setId: cardSet?.id, localId: file.slice(0, -3), file: `${folder}/${setName}/${file}` })
		}
	}
}

mkdirSync(dirname(resolve(out)), { recursive: true })
writeFileSync(resolve(out), JSON.stringify({ series, sets, cards }))
console.log(`${series.length} series, ${sets.length} sets, ${cards.length} cards -> ${out}`)
