param(
    [string]$Ndk = $env:ANDROID_NDK_HOME,
    [ValidateSet('arm64-v8a', 'x86_64', 'armeabi-v7a', 'x86')]
    [string[]]$Abi = @('arm64-v8a', 'x86_64', 'armeabi-v7a', 'x86')
)

$ErrorActionPreference = 'Stop'
if (!$Ndk) { $Ndk = Join-Path $env:ANDROID_HOME 'ndk/29.0.13846066' }
$compiler = (Get-Item "$Ndk/toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe").FullName
$targets = @{
    'arm64-v8a'   = @('arm64', 'aarch64-linux-android26')
    'x86_64'      = @('amd64', 'x86_64-linux-android26')
    'armeabi-v7a' = @('arm', 'armv7a-linux-androideabi26')
    'x86'         = @('386', 'i686-linux-android26')
}

$saved = @{}
foreach ($name in 'GOOS', 'GOARCH', 'CGO_ENABLED', 'CC', 'GOARM') {
    $saved[$name] = [Environment]::GetEnvironmentVariable($name)
}
Push-Location $PSScriptRoot
try {
    $env:GOOS = 'android'
    $env:CGO_ENABLED = '1'
    $env:GOARM = '7'
    foreach ($arch in $Abi) {
        $env:GOARCH, $triple = $targets[$arch]
        $env:CC = ('"{0}" --target={1}' -f $compiler, $triple)
        $output = New-Item -ItemType Directory -Force -Path "../app/src/main/jniLibs/$arch"
        $library = Join-Path $output.FullName 'liboutline_tunnel.so'
        go build -mod=readonly -trimpath -buildvcs=false -buildmode=c-shared -ldflags '-s -w -extldflags=-Wl,-z,max-page-size=16384' -o $library .
        if ($LASTEXITCODE -ne 0) { throw "Go build failed for $arch" }
        Remove-Item -LiteralPath (Join-Path $output.FullName 'liboutline_tunnel.h')
    }
} finally {
    Pop-Location
    foreach ($name in $saved.Keys) {
        [Environment]::SetEnvironmentVariable($name, $saved[$name])
    }
}
