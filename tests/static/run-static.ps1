<#
.SYNOPSIS
  Verificaciones estáticas (constitución: puertas de calidad): fmt, validate, tflint, checkov, plan y pruebas Maven.
  La salida se guarda en docs/evidencias/estatico.txt
#>
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$tf = Join-Path $root 'infra/envs/local'
$out = Join-Path $root 'docs/evidencias/estatico.txt'
$results = New-Object System.Collections.Generic.List[string]
$fail = 0
function Step($name, [scriptblock]$cmd) {
  $results.Add("`n===== $name =====")
  $o = & $cmd 2>&1 | Out-String
  $code = $LASTEXITCODE
  $results.Add($o)
  $results.Add("resultado: $(if ($code -eq 0) { 'OK' } else { "FALLO ($code)" })")
  if ($code -ne 0) { $script:fail++ }
}
Step 'terraform fmt -check -recursive' { terraform "-chdir=$root/infra" fmt -check -recursive }
Step 'terraform init -backend=false (validación)' { terraform "-chdir=$tf" init -backend=false -input=false }
Step 'terraform validate' { terraform "-chdir=$tf" validate }
Step 'tflint' { tflint --config "$root/infra/.tflint.hcl" --chdir "$root/infra" --recursive }
Step 'checkov (IaC)' { uv tool run --from checkov checkov -d $root/infra --quiet --compact --framework terraform }
Step 'terraform plan (revisar antes de aplicar)' { terraform "-chdir=$tf" plan -input=false -lock=false "-target=module.cluster.kind_cluster.this" }
Step 'Maven: compilación y pruebas unitarias (Java 21)' { mvn -B -ntp -f $root/services/pom.xml test }
$results | Set-Content $out -Encoding utf8
Write-Host "Salida en $out; pasos con fallo: $fail"
exit $(if ($fail) { 1 } else { 0 })
