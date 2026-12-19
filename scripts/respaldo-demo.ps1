# Respalda la demo nativa o restaura una copia en una base nueva del mismo clúster.
[CmdletBinding()]
param(
    [string]$RestoreFrom,
    [string]$PostgresBin = "$env:ProgramFiles\PostgreSQL\18\bin"
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$backups = Join-Path $root '.local\backups'
$backupId = [guid]::NewGuid().ToString('N')
$connection = @('-h', '127.0.0.1', '-p', '55484', '-U', 'nexbook', '--no-password')
$previousPassword = $env:PGPASSWORD
try {
    $env:PGPASSWORD = [IO.File]::ReadAllText((Join-Path $root '.local\demo\password'))
    if ($RestoreFrom) {
        $archive = (Resolve-Path -LiteralPath $RestoreFrom).Path
        & (Join-Path $PostgresBin 'pg_restore.exe') --list $archive | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Archivo PostgreSQL ilegible.' }
        $database = "nexbook_restore_$backupId"
        & (Join-Path $PostgresBin 'createdb.exe') @connection --template template0 $database
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear una base nueva.' }
        & (Join-Path $PostgresBin 'pg_restore.exe') @connection --single-transaction --no-owner --no-privileges -d $database $archive
        if ($LASTEXITCODE -ne 0) { throw "La restauración se revirtió en $database." }
        Write-Output $database
    } else {
        New-Item -ItemType Directory -Force -Path $backups | Out-Null
        $archive = Join-Path $backups ("demo-" + (Get-Date -Format 'yyyyMMdd-HHmmss') + "-$backupId.dump")
        $partial = "$archive.partial"
        & (Join-Path $PostgresBin 'pg_dump.exe') @connection --format=custom --file $partial --dbname postgres
        if ($LASTEXITCODE -ne 0) { throw "Respaldo incompleto. Revisa $partial." }
        Move-Item -LiteralPath $partial -Destination $archive
        Write-Output $archive
    }
} finally {
    $env:PGPASSWORD = $previousPassword
}
