# Alternativa a Compose para Windows con PostgreSQL 18 y Java 21 instalados.
[CmdletBinding()]
param(
    [int]$AppPort = 8080,
    [string]$PostgresBin = "$env:ProgramFiles\PostgreSQL\18\bin",
    [switch]$StopDatabase
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$demo = Join-Path $root '.local\demo'
$data = Join-Path $demo 'data'
$secret = Join-Path $demo 'password'
$pgCtl = Join-Path $PostgresBin 'pg_ctl.exe'
if ($StopDatabase) {
    & $pgCtl -D $data -m fast -w stop
    exit $LASTEXITCODE
}
$jar = Join-Path $root 'target\dental-0.1.0-SNAPSHOT.jar'
if (-not (Test-Path $jar)) { throw 'Primero compila la interfaz y ejecuta mvn package. Consulta el README.' }
if (-not (Test-Path $pgCtl)) { throw 'Indica la carpeta bin de PostgreSQL mediante -PostgresBin.' }
New-Item -ItemType Directory -Force -Path $demo | Out-Null
if (-not (Test-Path $secret)) {
    if (Test-Path $data) { throw 'Falta la clave de esta instancia local.' }
    $bytes = New-Object byte[] 32
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    [IO.File]::WriteAllText($secret, [Convert]::ToBase64String($bytes))
}
if (-not (Test-Path (Join-Path $data 'PG_VERSION'))) {
    & (Join-Path $PostgresBin 'initdb.exe') -D $data -U nexbook --auth=scram-sha-256 "--pwfile=$secret" --encoding=UTF8 --locale=C
    if ($LASTEXITCODE -ne 0) { throw 'initdb no pudo inicializar la base local.' }
}
& $pgCtl -D $data status | Out-Null
if ($LASTEXITCODE -ne 0) {
    $databaseLog = Join-Path $demo 'postgres.log'
    $startArgs = "-D `"$data`" -o `"-h 127.0.0.1 -p 55484`" -l `"$databaseLog`" -w start"
    $starter = Start-Process -FilePath $pgCtl -ArgumentList $startArgs -PassThru -WindowStyle Hidden
    $starter.WaitForExit()
    if ($starter.ExitCode -ne 0) { throw 'La instancia de demostración no arrancó. Revisa .local/demo/postgres.log.' }
}
# La base postgres pertenece exclusivamente al clúster privado creado arriba.
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:55484/postgres'
$env:DB_USER = 'nexbook'
$env:DB_PASSWORD = [IO.File]::ReadAllText($secret)
& java "-Dserver.address=127.0.0.1" "-Dserver.port=$AppPort" -jar $jar
exit $LASTEXITCODE
