import mysql from 'mysql2/promise'

const c = await mysql.createConnection({
  host: process.env.MYSQL_HOST || '127.0.0.1',
  port: Number(process.env.MYSQL_PORT || 3307),
  user: process.env.MYSQL_USER || 'root',
  password: process.env.MYSQL_PASSWORD || 'root',
  database: process.env.MYSQL_DATABASE || 'freetravel',
})

// checksums from Flyway validate error ("Resolved locally")
await c.query('UPDATE flyway_schema_history SET checksum = ? WHERE version = ?', [-848426999, '8'])
await c.query('UPDATE flyway_schema_history SET checksum = ? WHERE version = ?', [2050946977, '9'])

const [rows] = await c.query(
  "SELECT version, checksum, script, success FROM flyway_schema_history WHERE version IN ('8','9')",
)
console.log(rows)
await c.end()
