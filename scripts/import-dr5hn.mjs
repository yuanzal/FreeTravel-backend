/**
 * DR5HN Countries-States-Cities 离线导入
 *
 * 用法:
 *   npm run geo:import-dr5hn          # 下载 + 灌参考表 + 同步 destination 子集
 *   node scripts/import-dr5hn.mjs --fetch --import-ref --sync-dest
 *
 * 环境变量（默认对齐 application-local.yml）:
 *   MYSQL_HOST, MYSQL_PORT, MYSQL_USER, MYSQL_PASSWORD, MYSQL_DATABASE
 */
import fs from 'fs'
import path from 'path'
import { fileURLToPath } from 'url'
import https from 'https'
import { createGunzip } from 'zlib'
import { parse } from 'csv-parse'
import mysql from 'mysql2/promise'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const ROOT = path.resolve(__dirname, '..')
const CSC_DIR = path.join(ROOT, 'data/geo/csc')
const OVERRIDES_PATH = path.join(ROOT, 'data/geo/overrides.json')

const RELEASE = 'v3.2-export.7'
const RELEASE_BASE = `https://github.com/dr5hn/countries-states-cities-database/releases/download/${RELEASE}`

const FETCH_SOURCES = {
  countries: {
    url: 'https://raw.githubusercontent.com/dr5hn/countries-states-cities-database/master/json/countries.json',
    file: 'countries.json',
  },
  states: {
    url: 'https://raw.githubusercontent.com/dr5hn/countries-states-cities-database/master/json/states.json',
    file: 'states.json',
  },
  citiesCsv: {
    url: `${RELEASE_BASE}/csv-cities.csv.gz`,
    file: 'csv-cities.csv.gz',
  },
}

/** 热门 20 国：首都 + 按人口 Top 15 城市 */
const HOT_COUNTRIES_ISO3 = [
  'CHN', 'DEU', 'GBR', 'USA', 'AUS', 'ESP', 'KOR', 'SGP', 'MYS', 'VNM',
  'IDN', 'IND', 'CAN', 'MEX', 'BRA', 'FRA', 'JPN', 'THA', 'ITA', 'CHE',
]

/** 可进 destination 的 place_type；排除纯行政区噪声 */
const PLACE_TYPES_OK = new Set([
  'city', 'town', 'municipality', 'capital', 'locality', 'village', 'hamlet', '',
])

function isSelectableCity(row, stateNames) {
  const t = (row.place_type || '').toLowerCase()
  if (!PLACE_TYPES_OK.has(t)) return false
  // CSC 把法国等国的省/县人口挂在 type=city 上，与 state 同名则跳过（首都例外在外层处理）
  if (t === 'city' && stateNames.has(row.name_en)) return false
  return true
}

const HOT_CITY_TOP_N = 15

/** 保留 SEED 城市 ID，同步时不覆盖 intro/hot/name_cn */
const SEED_CITIES = [
  { id: 'PAR', countryIso3: 'FRA', names: ['Paris'] },
  { id: 'ZRH', countryIso3: 'CHE', names: ['Zurich'] },
  { id: 'NCE', countryIso3: 'FRA', names: ['Nice'] },
  { id: 'LYS', countryIso3: 'FRA', names: ['Lyon'] },
  { id: 'GVA', countryIso3: 'CHE', names: ['Geneva'] },
  { id: 'ROM', countryIso3: 'ITA', names: ['Rome'] },
  { id: 'TYO', countryIso3: 'JPN', names: ['Tokyo'] },
  { id: 'BKK', countryIso3: 'THA', names: ['Bangkok'] },
  { id: 'OSA', countryIso3: 'JPN', names: ['Osaka'] },
  { id: 'LON', countryIso3: 'GBR', names: ['London'] },
  { id: 'NYC', countryIso3: 'USA', names: ['New York', 'New York City'] },
  { id: 'LAX', countryIso3: 'USA', names: ['Los Angeles'] },
  { id: 'SYD', countryIso3: 'AUS', names: ['Sydney'] },
  { id: 'BCN', countryIso3: 'ESP', names: ['Barcelona'] },
  { id: 'BER', countryIso3: 'DEU', names: ['Berlin'] },
  { id: 'SIN', countryIso3: 'SGP', names: ['Singapore'] },
]

const REGION_TO_CONTINENT = {
  Asia: 'ASIA',
  Europe: 'EUROPE',
  Africa: 'AFRICA',
  'North America': 'NORTH_AMERICA',
  'South America': 'SOUTH_AMERICA',
  Oceania: 'OCEANIA',
}

const args = new Set(process.argv.slice(2))
const doFetch = args.has('--fetch') || args.has('--all')
const doImportRef = args.has('--import-ref') || args.has('--all')
const doSyncDest = args.has('--sync-dest') || args.has('--all')

if (!doFetch && !doImportRef && !doSyncDest) {
  console.error('请指定 --fetch / --import-ref / --sync-dest 或 npm run geo:import-dr5hn')
  process.exit(1)
}

function norm(s) {
  return (s || '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/[^a-z0-9]/g, '')
}

function truncate(s, max) {
  if (!s) return s
  return s.length <= max ? s : s.slice(0, max)
}

function download(url, dest) {
  return new Promise((resolve, reject) => {
    const file = fs.createWriteStream(dest)
    const req = (u) => {
      https.get(u, (res) => {
        if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) {
          req(res.headers.location)
          return
        }
        if (res.statusCode !== 200) {
          reject(new Error(`HTTP ${res.statusCode} for ${u}`))
          return
        }
        res.pipe(file)
        file.on('finish', () => {
          file.close(resolve)
        })
      }).on('error', reject)
    }
    req(url)
  })
}

async function fetchAll() {
  fs.mkdirSync(CSC_DIR, { recursive: true })
  for (const [key, { url, file }] of Object.entries(FETCH_SOURCES)) {
    const dest = path.join(CSC_DIR, file)
    console.log(`[fetch] ${key} → ${file}`)
    await download(url, dest)
    console.log(`[fetch] done ${file} (${fs.statSync(dest).size} bytes)`)
  }
}

function getDbConfig() {
  return {
    host: process.env.MYSQL_HOST || '127.0.0.1',
    port: Number(process.env.MYSQL_PORT || 3307),
    user: process.env.MYSQL_USER || 'root',
    password: process.env.MYSQL_PASSWORD || 'root',
    database: process.env.MYSQL_DATABASE || 'freetravel',
  }
}

async function batchInsert(conn, table, columns, rows, chunkSize = 500) {
  if (!rows.length) return
  for (let i = 0; i < rows.length; i += chunkSize) {
    const chunk = rows.slice(i, i + chunkSize)
    const placeholders = chunk.map(() => `(${columns.map(() => '?').join(',')})`).join(',')
    const sql = `INSERT IGNORE INTO ${table} (${columns.join(',')}) VALUES ${placeholders}`
    const values = chunk.flatMap((row) => columns.map((c) => row[c]))
    await conn.query(sql, values)
  }
}

async function assertV8Schema(conn) {
  const [tables] = await conn.query("SHOW TABLES LIKE 'geo_csc_city'")
  if (!tables.length) {
    throw new Error(
      'geo_csc_city 表不存在。请先启动 TravelApplication（profile=local）让 Flyway 执行 V8，或手动运行 src/main/resources/db/migration/V8__geo_csc_reference.sql',
    )
  }
  const [cols] = await conn.query("SHOW COLUMNS FROM destination LIKE 'featured'")
  if (!cols.length) {
    throw new Error('destination.featured 列不存在，请先应用 Flyway V10')
  }
}

async function importReference(conn) {
  await assertV8Schema(conn)
  const countriesPath = path.join(CSC_DIR, 'countries.json')
  const statesPath = path.join(CSC_DIR, 'states.json')
  const citiesGz = path.join(CSC_DIR, 'csv-cities.csv.gz')

  if (!fs.existsSync(countriesPath) || !fs.existsSync(statesPath) || !fs.existsSync(citiesGz)) {
    throw new Error('缺少 CSC 数据文件，请先运行 --fetch')
  }

  const countries = JSON.parse(fs.readFileSync(countriesPath, 'utf8'))
  const states = JSON.parse(fs.readFileSync(statesPath, 'utf8'))

  console.log('[import-ref] truncate geo_csc_* …')
  await conn.query('TRUNCATE TABLE geo_csc_city')
  await conn.query('TRUNCATE TABLE geo_csc_state')
  await conn.query('TRUNCATE TABLE geo_csc_country')

  const countryRows = countries
    .filter((c) => c.region !== 'Antarctica')
    .map((c) => ({
      csc_id: c.id,
      iso2: c.iso2,
      iso3: c.iso3,
      name_en: truncate(c.name, 128),
      name_zh: truncate(c.translations?.['zh-CN'] || null, 128),
      region: truncate(c.region, 64),
      capital: truncate(c.capital, 128),
      population: c.population ?? null,
      latitude: c.latitude ?? null,
      longitude: c.longitude ?? null,
    }))

  console.log(`[import-ref] countries ${countryRows.length}`)
  await batchInsert(
    conn,
    'geo_csc_country',
    ['csc_id', 'iso2', 'iso3', 'name_en', 'name_zh', 'region', 'capital', 'population', 'latitude', 'longitude'],
    countryRows,
  )

  const stateRows = states.map((s) => ({
    csc_id: s.id,
    country_iso2: s.country_code,
    state_code: truncate(s.state_code || s.iso2 || null, 16),
    name_en: truncate(s.name, 128),
    latitude: s.latitude ?? null,
    longitude: s.longitude ?? null,
  }))

  console.log(`[import-ref] states ${stateRows.length}`)
  await batchInsert(
    conn,
    'geo_csc_state',
    ['csc_id', 'country_iso2', 'state_code', 'name_en', 'latitude', 'longitude'],
    stateRows,
  )

  console.log('[import-ref] cities from csv (streaming) …')
  let cityCount = 0
  let cityBatch = []
  const seenCityIds = new Set()
  const cityColumns = ['csc_id', 'country_iso2', 'state_csc_id', 'name_en', 'latitude', 'longitude', 'population', 'timezone', 'place_type']

  const cityStream = fs.createReadStream(citiesGz)
    .pipe(createGunzip())
    .pipe(parse({ columns: true, skip_empty_lines: true }))

  for await (const row of cityStream) {
    const cscId = Number(row.id)
    if (!Number.isFinite(cscId) || seenCityIds.has(cscId)) continue
    seenCityIds.add(cscId)
    const pop = row.population ? Number(row.population) : null
    cityBatch.push({
      csc_id: cscId,
      country_iso2: row.country_code,
      state_csc_id: row.state_id ? Number(row.state_id) : null,
      name_en: truncate(row.name, 128),
      latitude: row.latitude,
      longitude: row.longitude,
      population: Number.isFinite(pop) ? pop : null,
      timezone: truncate(row.timezone || null, 64),
      place_type: truncate(row.type || null, 32),
    })
    if (cityBatch.length >= 2000) {
      await batchInsert(conn, 'geo_csc_city', cityColumns, cityBatch)
      cityCount += cityBatch.length
      cityBatch = []
      if (cityCount % 20000 === 0) console.log(`[import-ref] cities … ${cityCount}`)
    }
  }
  if (cityBatch.length) {
    await batchInsert(conn, 'geo_csc_city', cityColumns, cityBatch)
    cityCount += cityBatch.length
  }
  console.log(`[import-ref] cities total ${cityCount}`)
}

function buildSeedCityLookup() {
  const byNorm = new Map()
  for (const seed of SEED_CITIES) {
    for (const name of seed.names) {
      byNorm.set(`${seed.countryIso3}:${norm(name)}`, seed.id)
    }
  }
  return byNorm
}

function resolveSeedCityId(countryIso3, cityName, seedLookup) {
  const key = `${countryIso3}:${norm(cityName)}`
  if (seedLookup.has(key)) return seedLookup.get(key)
  const n = norm(cityName)
  for (const [k, id] of seedLookup) {
    if (k.startsWith(`${countryIso3}:`) && (n.includes(k.split(':')[1]) || k.split(':')[1].includes(n))) {
      return id
    }
  }
  return null
}

function findCapitalCity(country, cities) {
  if (!country.capital) return null
  const capNorm = norm(country.capital)
  return cities.find((c) => norm(c.name_en) === capNorm)
    || cities.find((c) => norm(c.name_en).startsWith(capNorm) || capNorm.startsWith(norm(c.name_en)))
}

function cityDestId(countryIso3, cscId, seedId) {
  if (seedId) return seedId
  return truncate(`C${countryIso3}_${cscId}`, 16)
}

function regionDestId(iso3, stateCode) {
  const code = (stateCode || '').trim()
  if (!code) return truncate(`${iso3}-R`, 16)
  return truncate(`${iso3}-${code}`, 16)
}

async function syncDestination(conn) {
  const overrides = JSON.parse(fs.readFileSync(OVERRIDES_PATH, 'utf8'))
  const skipIso3 = new Set(overrides.skipCountryIso3 || [])
  const skipStateCscIds = new Set(overrides.skipStateCscIds || [])
  const skipCodesByCountry = overrides.skipRegionCodesByCountry || {}
  const seedLookup = buildSeedCityLookup()

  const statesPath = path.join(CSC_DIR, 'states.json')
  const statesJson = JSON.parse(fs.readFileSync(statesPath, 'utf8'))
  // 界面语言 zh-CN：name_cn = translations[zh-CN]（无则暂用英文，便于前端判断「无所选语言」）
  // name_native = CSC native（无则用英文）；列表：有中文则「中文+native」，否则「英文+native」
  const stateZhById = new Map(
    statesJson.map((s) => [s.id, s.translations?.['zh-CN'] || null]),
  )
  const stateNativeById = new Map(
    statesJson.map((s) => [s.id, s.native || s.name]),
  )
  const stateCodeById = new Map(
    statesJson.map((s) => [s.id, s.iso2 || s.state_code || String(s.id)]),
  )

  const [countries] = await conn.query('SELECT * FROM geo_csc_country ORDER BY iso3')
  const [existingRows] = await conn.query(
    'SELECT id, data_source, intro_md, hot, hot_rank, name_cn, external_source, external_id FROM destination',
  )
  const existing = new Map(existingRows.map((r) => [r.id, r]))
  const existingByExternal = new Map(
    existingRows
      .filter((r) => r.external_source && r.external_id)
      .map((r) => [`${r.external_source}-${r.external_id}`, r]),
  )

  let regionsUpserted = 0
  let inserted = 0
  let updatedSeed = 0
  let updatedCsc = 0

  // 清理旧版扁平 CSC 城市（非推荐、挂在国家下）
  const [del] = await conn.query(
    `DELETE d FROM destination d
     INNER JOIN destination c ON d.parent_id = c.id AND c.level = 'COUNTRY'
     WHERE d.data_source = 'CSC' AND d.level = 'CITY' AND d.featured = 0`,
  )
  console.log(`[sync-dest] removed stale flat CSC cities: ${del.affectedRows ?? 0}`)

  if (skipStateCscIds.size) {
    const ids = [...skipStateCscIds].join(',')
    const [delReg] = await conn.query(
      `DELETE FROM destination WHERE level = 'REGION' AND external_source = 'CSC' AND external_id IN (${ids})`,
    )
    console.log(`[sync-dest] removed skip-state regions: ${delReg.affectedRows ?? 0}`)
  }
  await conn.query("DELETE FROM destination WHERE id = 'CHN-TW'")
  await conn.query("DELETE FROM destination WHERE parent_id = 'CHN-TW'")

  const seenRegionNameByCountry = new Map()

  for (const country of countries) {
    if (skipIso3.has(country.iso3)) continue

    const isHot = HOT_COUNTRIES_ISO3.includes(country.iso3)
    const continent = REGION_TO_CONTINENT[country.region]
    if (!continent) continue

    const [stateRows] = await conn.query(
      'SELECT csc_id, country_iso2, state_code, name_en FROM geo_csc_state WHERE country_iso2 = ?',
      [country.iso2],
    )
    const regionIdByStateCscId = new Map()

    for (const state of stateRows) {
      const code = state.state_code || stateCodeById.get(state.csc_id) || String(state.csc_id)
      if (skipStateCscIds.has(state.csc_id)) continue
      const skipCodes = skipCodesByCountry[country.iso3]
      if (skipCodes && skipCodes.includes(code)) continue

      const nameEn = truncate(state.name_en, 128)
      if (!seenRegionNameByCountry.has(country.iso3)) {
        seenRegionNameByCountry.set(country.iso3, new Set())
      }
      const seenNames = seenRegionNameByCountry.get(country.iso3)
      if (seenNames.has(nameEn)) continue
      seenNames.add(nameEn)

      const regionId = regionDestId(country.iso3, code)
      regionIdByStateCscId.set(state.csc_id, regionId)
      const nameNative = truncate(stateNativeById.get(state.csc_id) || nameEn, 128)
      const zh = stateZhById.get(state.csc_id)
      const nameCn = truncate(zh || nameEn, 128)
      const searchText = truncate(`${nameCn} ${nameNative} ${nameEn} ${regionId}`, 512)
      const extId = String(state.csc_id)

      const prev = existing.get(regionId)
      if (prev && prev.data_source === 'SEED') continue

      await conn.query(
        `INSERT INTO destination
          (id, name_cn, name_en, name_native, continent, parent_id, level, population_tier, data_source,
           external_source, external_id, search_text, tags_json, hot, hot_rank, featured)
         VALUES (?, ?, ?, ?, ?, ?, 'REGION', 'NORMAL', 'CSC', 'CSC', ?, ?, '["地区"]', 0, NULL, 0)
         ON DUPLICATE KEY UPDATE
           name_en = VALUES(name_en),
           name_native = VALUES(name_native),
           name_cn = IF(data_source = 'SEED', name_cn, VALUES(name_cn)),
           continent = VALUES(continent),
           parent_id = VALUES(parent_id),
           level = 'REGION',
           external_source = 'CSC',
           external_id = VALUES(external_id),
           search_text = VALUES(search_text),
           data_source = IF(data_source = 'SEED', data_source, 'CSC')`,
        [regionId, nameCn, nameEn, nameNative, continent, country.iso3, extId, searchText],
      )
      regionsUpserted++
      existing.set(regionId, { id: regionId, data_source: 'CSC' })
    }

    const [cities] = await conn.query(
      `SELECT csc_id, name_en, latitude, longitude, population, timezone, place_type, state_csc_id
       FROM geo_csc_city WHERE country_iso2 = ?`,
      [country.iso2],
    )
    const [stateNames] = await conn.query(
      'SELECT name_en FROM geo_csc_state WHERE country_iso2 = ?',
      [country.iso2],
    )
    const stateNameSet = new Set(stateNames.map((s) => s.name_en))
    const cityLike = cities.filter((c) => isSelectableCity(c, stateNameSet))

    if (!isHot) continue

    const selected = new Map()
    const capital = findCapitalCity(country, cities)
    if (capital) selected.set(capital.csc_id, capital)

    const sorted = [...cityLike].sort((a, b) => (b.population || 0) - (a.population || 0))
    for (const c of sorted.slice(0, HOT_CITY_TOP_N)) {
      selected.set(c.csc_id, c)
    }

    for (const city of selected.values()) {
      const seedId = resolveSeedCityId(country.iso3, city.name_en, seedLookup)
      let destId = cityDestId(country.iso3, city.csc_id, seedId)
      const extId = String(city.csc_id)
      const extRow = existingByExternal.get(`CSC-${extId}`)
      if (extRow) destId = extRow.id
      const nameEn = truncate(city.name_en, 128)
      const nameCn = truncate(nameEn, 128)
      const parentId = city.state_csc_id && regionIdByStateCscId.has(city.state_csc_id)
        ? regionIdByStateCscId.get(city.state_csc_id)
        : country.iso3
      const searchText = truncate(`${nameCn} ${nameEn} ${destId}`, 512)

      const prev = existing.get(destId)
      if (prev && prev.data_source === 'SEED') {
        await conn.query(
          `UPDATE destination SET
            external_source = 'CSC', external_id = ?,
            latitude = ?, longitude = ?, timezone = ?,
            search_text = ?, featured = 1
           WHERE id = ?`,
          [extId, city.latitude, city.longitude, city.timezone, searchText, destId],
        )
        updatedSeed++
        continue
      }

      if (prev) {
        await conn.query(
          `UPDATE destination SET
            name_en = ?, continent = ?, parent_id = ?, level = 'CITY',
            external_source = 'CSC', external_id = ?,
            latitude = ?, longitude = ?, timezone = ?,
            data_source = 'CSC', search_text = ?, tags_json = '["城市"]', featured = 1
           WHERE id = ?`,
          [nameEn, continent, parentId, extId, city.latitude, city.longitude, city.timezone, searchText, destId],
        )
        updatedCsc++
      } else {
        await conn.query(
          `INSERT INTO destination
            (id, name_cn, name_en, continent, parent_id, level, population_tier, data_source,
             external_source, external_id, latitude, longitude, timezone, search_text, tags_json, hot, hot_rank, featured)
           VALUES (?, ?, ?, ?, ?, 'CITY', 'HOT', 'CSC', 'CSC', ?, ?, ?, ?, ?, '["城市"]', 0, NULL, 1)`,
          [destId, nameCn, nameEn, continent, parentId, extId, city.latitude, city.longitude, city.timezone, searchText],
        )
        inserted++
        existing.set(destId, { id: destId, data_source: 'CSC' })
        existingByExternal.set(`CSC-${extId}`, { id: destId, data_source: 'CSC' })
      }
    }
  }

  const [dedupe] = await conn.query(`
    DELETE d FROM destination d
    INNER JOIN destination keeper ON keeper.level = 'REGION' AND keeper.parent_id = d.parent_id
      AND keeper.name_en = d.name_en AND keeper.id < d.id
    WHERE d.level = 'REGION' AND d.data_source = 'CSC'
  `)
  console.log(`[sync-dest] deduped duplicate region names: ${dedupe.affectedRows ?? 0}`)

  console.log(
    `[sync-dest] regions=${regionsUpserted} featuredCities inserted=${inserted} updatedCsc=${updatedCsc} patchedSeed=${updatedSeed}`,
  )
}

async function main() {
  if (doFetch) await fetchAll()

  if (doImportRef || doSyncDest) {
    const conn = await mysql.createConnection(getDbConfig())
    try {
      if (doImportRef) await importReference(conn)
      if (doSyncDest) await syncDestination(conn)
    } finally {
      await conn.end()
    }
  }

  console.log('done')
}

main().catch((e) => {
  console.error(e)
  process.exit(1)
})
