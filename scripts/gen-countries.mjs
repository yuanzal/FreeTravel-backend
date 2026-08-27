import fs from 'fs'

const contField = { ASIA: 'ASIA', EUR: 'EUROPE', NOAM: 'NORTH_AMERICA', SOAM: 'SOUTH_AMERICA', AFR: 'AFRICA', OCE: 'OCEANIA' }
const hot = new Set(['CHN','DEU','GBR','USA','AUS','ESP','KOR','SGP','MYS','VNM','IDN','IND','CAN','MEX','BRA','ZAF','EGY','ARE','TUR','NLD','AUT','PRT','GRC','NOR','SWE','DNK','POL','CZE','HUN','ROU','NZL','FJI','FRA','JPN','THA','ITA','CHE'])
const niche = new Set(['AND','LIE','MCO','SMR','VAT','NRU','TUV','STP','COM','CPV','GNB','KIR','MHL','WSM','TON','PLW','SLB','VUT','FSM','DMA','GRD','KNA','LCA','VCT','ATG','BRB','TTO','BTN','BRN','TLS','SWZ','LSO','GMB','GNQ','ERI','SOM','SSD','CAF','TCD'])
const existing = new Set(['FRA','CHE','ITA','JPN','THA','PAR','ZRH','EUR','ASIA','NOAM','SOAM','AFR','OCE'])

const countries = JSON.parse(fs.readFileSync(new URL('../data/geo/countries.json', import.meta.url), 'utf8'))

function esc(s) {
  return s.replace(/'/g, "''")
}

const lines = ['-- M8 · 全球国家种子（由 data/geo/countries.json 生成）']
for (const c of countries) {
  if (existing.has(c.id)) continue
  const continent = contField[c.parent]
  const tier = hot.has(c.id) ? 'HOT' : (niche.has(c.id) ? 'NICHE' : 'NORMAL')
  lines.push(
    `INSERT INTO destination (id, name_cn, name_en, continent, parent_id, level, iso_code, population_tier, data_source, search_text, tags_json, hot, hot_rank) VALUES ('${c.id}', '${esc(c.nameCn)}', '${esc(c.nameEn)}', '${continent}', '${c.parent}', 'COUNTRY', '${c.id}', '${tier}', 'SEED', '${esc(c.nameCn)} ${esc(c.nameEn)} ${c.id}', '["国家"]', 0, NULL) ON DUPLICATE KEY UPDATE name_cn='${esc(c.nameCn)}', name_en='${esc(c.nameEn)}', level='COUNTRY', parent_id='${c.parent}', search_text='${esc(c.nameCn)} ${esc(c.nameEn)} ${c.id}';`,
  )
}

const cities = [
  ['TYO', '东京', 'Tokyo', 'JPN', 'ASIA'],
  ['OSA', '大阪', 'Osaka', 'JPN', 'ASIA'],
  ['LON', '伦敦', 'London', 'GBR', 'EUROPE'],
  ['NYC', '纽约', 'New York', 'USA', 'NORTH_AMERICA'],
  ['LAX', '洛杉矶', 'Los Angeles', 'USA', 'NORTH_AMERICA'],
  ['SYD', '悉尼', 'Sydney', 'AUS', 'OCEANIA'],
  ['ROM', '罗马', 'Rome', 'ITA', 'EUROPE'],
  ['BCN', '巴塞罗那', 'Barcelona', 'ESP', 'EUROPE'],
  ['BER', '柏林', 'Berlin', 'DEU', 'EUROPE'],
  ['BKK', '曼谷', 'Bangkok', 'THA', 'ASIA'],
  ['SIN', '新加坡', 'Singapore City', 'SGP', 'ASIA'],
]

for (const [id, cn, en, parent, cont] of cities) {
  if (existing.has(id)) continue
  lines.push(
    `INSERT INTO destination (id, name_cn, name_en, continent, parent_id, level, population_tier, data_source, search_text, tags_json, hot, hot_rank) VALUES ('${id}', '${esc(cn)}', '${esc(en)}', '${cont}', '${parent}', 'CITY', 'HOT', 'SEED', '${esc(cn)} ${esc(en)} ${id}', '["城市"]', 0, NULL) ON DUPLICATE KEY UPDATE level='CITY', parent_id='${parent}', search_text='${esc(cn)} ${esc(en)} ${id}';`,
  )
}

const out = new URL('../src/main/resources/db/migration/V6__seed_global_countries.sql', import.meta.url)
fs.writeFileSync(out, lines.join('\n'))
console.log('generated', lines.length, 'statements')
