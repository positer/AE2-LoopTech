param(
    [string]$WorkspaceRoot = (Split-Path -Parent $PSScriptRoot),
    [switch]$IconOnly
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function Set-Pixel {
    param($Bitmap, [int]$X, [int]$Y, [string]$Color)
    $Bitmap.SetPixel($X, $Y, [System.Drawing.ColorTranslator]::FromHtml($Color))
}

function Fill-Rect {
    param($Bitmap, [int]$X0, [int]$Y0, [int]$X1, [int]$Y1, [string]$Color)
    for ($y = $Y0; $y -le $Y1; $y++) {
        for ($x = $X0; $x -le $X1; $x++) {
            Set-Pixel $Bitmap $x $y $Color
        }
    }
}

function New-MachineFace {
    $bitmap = [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    Fill-Rect $bitmap 0 0 15 15 '#46515b'
    Fill-Rect $bitmap 1 1 14 14 '#9aa6ae'
    Fill-Rect $bitmap 2 2 13 13 '#303941'
    Fill-Rect $bitmap 3 3 12 12 '#151b21'
    foreach ($point in @(@(2,2), @(13,2), @(2,13), @(13,13))) {
        Set-Pixel $bitmap $point[0] $point[1] '#d6dde1'
    }
    foreach ($point in @(@(0,15), @(15,15), @(15,0))) {
        Set-Pixel $bitmap $point[0] $point[1] '#222a31'
    }
    return $bitmap
}

function New-RingTexture {
    param([bool]$Connected)
    $bitmap = New-MachineFace
    $dim = if ($Connected) { '#168f8a' } else { '#315456' }
    $bright = if ($Connected) { '#62f5df' } else { '#557779' }
    $core = if ($Connected) { '#bafff4' } else { '#263b3d' }
    for ($x = 5; $x -le 10; $x++) {
        Set-Pixel $bitmap $x 4 $dim
        Set-Pixel $bitmap $x 11 $dim
    }
    for ($y = 5; $y -le 10; $y++) {
        Set-Pixel $bitmap 4 $y $dim
        Set-Pixel $bitmap 11 $y $dim
    }
    foreach ($point in @(@(7,4), @(8,4), @(11,7), @(11,8), @(7,11), @(8,11), @(4,7), @(4,8))) {
        Set-Pixel $bitmap $point[0] $point[1] $bright
    }
    Fill-Rect $bitmap 6 6 9 9 '#202a30'
    foreach ($point in @(@(7,6), @(8,6), @(9,7), @(9,8), @(8,9), @(7,9), @(6,8), @(6,7))) {
        Set-Pixel $bitmap $point[0] $point[1] $core
    }
    return $bitmap
}

function New-SupercomputerTexture {
    param([bool]$Connected)
    $bitmap = [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    Fill-Rect $bitmap 0 0 15 15 '#2a333b'
    Fill-Rect $bitmap 1 1 14 14 '#9aa6ae'
    Fill-Rect $bitmap 2 2 13 13 '#39434c'
    Fill-Rect $bitmap 3 3 12 12 '#151b21'
    foreach ($point in @(@(2,2), @(13,2), @(13,13), @(2,13))) {
        Set-Pixel $bitmap $point[0] $point[1] '#d6dde1'
    }

    $lane = if ($Connected) { '#32a9d8' } else { '#354e59' }
    $laneHighlight = if ($Connected) { '#7ee8ff' } else { '#50646d' }
    $pulse = if ($Connected) { '#ffc857' } else { '#5d553d' }
    $core = if ($Connected) { '#f7fbff' } else { '#59656d' }

    # Two horizontal and two vertical compute rails form a rotationally symmetric hash core.
    foreach ($point in @(
            @(6,3), @(6,4), @(6,5), @(6,6), @(6,7), @(6,8), @(6,9), @(6,10), @(6,11), @(6,12),
            @(9,3), @(9,4), @(9,5), @(9,6), @(9,7), @(9,8), @(9,9), @(9,10), @(9,11), @(9,12),
            @(3,6), @(4,6), @(5,6), @(7,6), @(8,6), @(10,6), @(11,6), @(12,6),
            @(3,9), @(4,9), @(5,9), @(7,9), @(8,9), @(10,9), @(11,9), @(12,9))) {
        Set-Pixel $bitmap $point[0] $point[1] $lane
    }
    foreach ($point in @(@(6,6), @(9,6), @(9,9), @(6,9))) {
        Set-Pixel $bitmap $point[0] $point[1] $laneHighlight
    }
    foreach ($point in @(@(6,3), @(9,3), @(12,6), @(12,9),
                         @(6,12), @(9,12), @(3,6), @(3,9))) {
        Set-Pixel $bitmap $point[0] $point[1] $pulse
    }
    foreach ($point in @(@(6,6), @(9,6), @(9,9), @(6,9))) {
        Set-Pixel $bitmap $point[0] $point[1] $core
    }
    return $bitmap
}

function Assert-RotationalSymmetry {
    param($Bitmap, [string]$Name)
    for ($y = 0; $y -lt 16; $y++) {
        for ($x = 0; $x -lt 16; $x++) {
            if ($Bitmap.GetPixel($x, $y).ToArgb() -ne $Bitmap.GetPixel(15 - $y, $x).ToArgb()) {
                throw "$Name is not invariant under a 90-degree rotation at ($x,$y)."
            }
        }
    }
}

function New-LoopCrystalIcon {
    param([string]$SpritePath)

    $framed = [System.Drawing.Bitmap]::new(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $background = [System.Drawing.ColorTranslator]::FromHtml('#0B1119')
    for ($y = 0; $y -lt 64; $y++) {
        for ($x = 0; $x -lt 64; $x++) { $framed.SetPixel($x, $y, $background) }
    }

    # Copy the fourth 16x16 animation frame verbatim at 3x, without interpolation.
    $sheet = [System.Drawing.Bitmap]::new($SpritePath)
    try {
        if ($sheet.Width -ne 16 -or $sheet.Height -lt 64) { throw "Unexpected Loop Crystal sheet: $SpritePath" }
        for ($y = 0; $y -lt 48; $y++) {
            for ($x = 0; $x -lt 48; $x++) {
                $pixel = $sheet.GetPixel([Math]::Floor($x / 3), 48 + [Math]::Floor($y / 3))
                if ($pixel.A -gt 0) { $framed.SetPixel(7 + $x, 6 + $y, $pixel) }
            }
        }
    } finally { $sheet.Dispose() }

    # The gap between AE2 and LPT clears the lowest three pixels of the crystal.
    $letters = @(
        '011110/110011/110011/111111/110011/110011',
        '111111/110000/110000/111110/110000/111111',
        '111110/000011/000011/011110/110000/111111',
        '110000/110000/110000/110000/110000/111111',
        '111110/110011/110011/111110/110000/110000',
        '111111/001100/001100/001100/001100/001100'
    )
    for ($i = 0; $i -lt $letters.Count; $i++) {
        $rows = $letters[$i].Split('/')
        $left = if ($i -lt 3) { 7 + 8 * $i } else { 35 + 8 * ($i - 3) }
        $ink = if ($i -lt 3) { '#F4F8FF' } else { '#62F5DF' }
        for ($y = 0; $y -lt $rows.Count; $y++) {
            for ($x = 0; $x -lt 6; $x++) {
                if ($rows[$y][$x] -eq '1') { Set-Pixel $framed ($left + $x) (52 + $y) $ink }
            }
        }
    }

    $viewportLayers = @(
        @{ Inset = 0; Color = '#11181e' },
        @{ Inset = 1; Color = '#11181e' },
        @{ Inset = 2; Color = '#72838d' },
        @{ Inset = 3; Color = '#62f5df' },
        @{ Inset = 4; Color = '#26343c' }
    )
    foreach ($layer in $viewportLayers) {
        $minimum = [int]$layer.Inset
        $maximum = 63 - $minimum
        for ($offset = $minimum; $offset -le $maximum; $offset++) {
            Set-Pixel $framed $offset $minimum $layer.Color
            Set-Pixel $framed $offset $maximum $layer.Color
            Set-Pixel $framed $minimum $offset $layer.Color
            Set-Pixel $framed $maximum $offset $layer.Color
        }
    }

    return $framed
}

foreach ($version in @('neoforge-1.21.1', 'neoforge-26.1.2')) {
    $resources = Join-Path $WorkspaceRoot "versions\$version\src\main\resources"
    $icon = New-LoopCrystalIcon (Join-Path $resources 'assets/ae2lpt/textures/item/loop_crystal.png')
    try {
        $icon.Save((Join-Path $resources 'ae2lightoptimizer.png'), [System.Drawing.Imaging.ImageFormat]::Png)
    } finally { $icon.Dispose() }
}
Write-Output 'Assembled both 64x64 AE2LPT icons from the original Loop Crystal sprite.'
if ($IconOnly) { return }

$textures = @{
    'recipe_ring_solver_terminal.png' = (New-RingTexture $false)
    'recipe_ring_solver_terminal_connected.png' = (New-RingTexture $true)
    'supercomputing_crafting_optimizer_interface.png' = (New-SupercomputerTexture $false)
    'supercomputing_crafting_optimizer_interface_connected.png' = (New-SupercomputerTexture $true)
}

Assert-RotationalSymmetry $textures['supercomputing_crafting_optimizer_interface.png'] 'Offline supercomputer texture'
Assert-RotationalSymmetry $textures['supercomputing_crafting_optimizer_interface_connected.png'] 'Connected supercomputer texture'

foreach ($version in @('neoforge-1.21.1', 'neoforge-26.1.2')) {
    $target = Join-Path $WorkspaceRoot "versions\$version\src\main\resources\assets\ae2lpt\textures\block"
    New-Item -ItemType Directory -Force -Path $target | Out-Null
    foreach ($entry in $textures.GetEnumerator()) {
        $entry.Value.Save((Join-Path $target $entry.Key), [System.Drawing.Imaging.ImageFormat]::Png)
    }
}

foreach ($bitmap in $textures.Values) {
    $bitmap.Dispose()
}

Write-Output 'Generated four opaque 16x16 block textures for both maintained versions.'
