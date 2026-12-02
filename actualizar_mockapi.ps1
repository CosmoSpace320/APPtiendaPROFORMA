$ErrorActionPreference = "Stop"

$endpoint = "https://6af519abf6270fa08d67b5f9.mockapi.io/productos"
$dataFile = Join-Path $PSScriptRoot "productos_tacnalaptop.json"

if (-not (Test-Path -LiteralPath $dataFile)) {
    throw "No se encontro el archivo de datos: $dataFile"
}

$products = Get-Content -Raw -LiteralPath $dataFile | ConvertFrom-Json
if ($products.Count -ne 35) {
    throw "Se esperaban 35 productos en el archivo; se encontraron $($products.Count)."
}

$currentProducts = Invoke-RestMethod -Uri $endpoint -Method Get
$currentIds = @($currentProducts | ForEach-Object { "$($_.id)" } | Sort-Object)
$replacementIds = @($products | ForEach-Object { "$($_.id)" } | Sort-Object)
if (($currentIds -join ",") -ne ($replacementIds -join ",")) {
    throw "Los IDs actuales de MockAPI no coinciden con los IDs del archivo. No se modifico ningun registro."
}

Write-Output "Se actualizaran los 35 productos existentes. No se eliminaran registros."
$confirmation = Read-Host "Escribe REEMPLAZAR para continuar"
if ($confirmation -cne "REEMPLAZAR") {
    Write-Output "Operacion cancelada; MockAPI no fue modificada."
    exit 0
}

$updated = 0
foreach ($product in $products) {
    $body = [ordered]@{
        nombre = $product.nombre
        marca = $product.marca
        categoria = $product.categoria
        precio = $product.precio
        stock = $product.stock
        imagen = $product.imagen
    }
    $json = ConvertTo-Json -InputObject $body -Depth 4 -Compress
    $bodyBytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    Invoke-RestMethod `
        -Uri "$endpoint/$($product.id)" `
        -Method Put `
        -ContentType "application/json; charset=utf-8" `
        -Body $bodyBytes | Out-Null
    $updated++
    Write-Output "Actualizado producto $($product.id): $($product.nombre)"
}

$verifiedProducts = Invoke-RestMethod -Uri $endpoint -Method Get
if ($verifiedProducts.Count -ne 35) {
    throw "Se actualizaron $updated registros, pero la verificacion encontro $($verifiedProducts.Count)."
}

Write-Output "Listo: $updated productos actualizados y verificados en MockAPI."
