param(
    [int]$Puerto = 8085,
    [int]$Peticiones = 6
)

foreach ($version in 'v1', 'v2') {
    $url = "http://localhost:$Puerto/api/$version/libros"
    Write-Host "`n$url"

    foreach ($numero in (1..$Peticiones)) {
        $respuesta = Invoke-WebRequest -UseBasicParsing -Uri $url -TimeoutSec 5
        $nodo = $respuesta.Headers['X-Node'] -join ', '
        Write-Host "$numero. HTTP $($respuesta.StatusCode) | $nodo | $($respuesta.Content)"
    }
}