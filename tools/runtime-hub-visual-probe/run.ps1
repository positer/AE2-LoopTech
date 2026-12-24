[CmdletBinding()]
param(
 [Parameter(Mandatory)][ValidateSet('1.21.1','26.1.2')][string]$Generation,
 [Parameter(Mandatory)][string]$EvidenceDir,
 [string]$CandidateResourcePack,
 [string]$FrozenProductionJar,
 [string[]]$OptionalAddonJar=@(),
 [string[]]$OnlyProbes=@(),
 [switch]$RunFunctionalChecks,
 [switch]$RingAfterUi,
 [switch]$FastCpuProbe,
 [switch]$CheckpointCpu,
 [string]$ResumeQaFrom,
 [string]$ResumeLightFrom
)
$ErrorActionPreference='Stop'
# An isolated development run. No existing save, client, PCL profile, or user's options are touched.
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$evidence=[IO.Path]::GetFullPath($EvidenceDir)
if(Test-Path -LiteralPath $evidence){throw 'Choose a new evidence directory; previous runs are immutable.'}
$game=Join-Path $evidence 'game'
New-Item -ItemType Directory -Path $game|Out-Null
# Real loading errors still halt and remain in the logs. Suppress only the informational
# NeoForge warning modal in this unattended *isolated* development profile.
$config=Join-Path $game 'config';New-Item -ItemType Directory -Path $config|Out-Null
[IO.File]::WriteAllText((Join-Path $config 'neoforge-client.toml'),"showLoadWarnings = false`n",[Text.UTF8Encoding]::new($false))
$mods=Join-Path $game 'mods';New-Item -ItemType Directory -Path $mods|Out-Null
foreach($source in $OptionalAddonJar) {
 $addon=Get-Item -LiteralPath $source
 if($addon.Extension -ne '.jar'){throw 'Optional addon must be an installed Minecraft .jar'}
 Copy-Item -LiteralPath $addon.FullName -Destination (Join-Path $mods $addon.Name)
}
if($OptionalAddonJar){Get-ChildItem -LiteralPath $mods -File|Get-FileHash -Algorithm SHA256|Select Hash,Path|ConvertTo-Json|Set-Content (Join-Path $evidence 'optional-addons.json') -Encoding utf8}
$options=@('lang:zh_cn','guiScale:2','tutorialStep:none','renderDistance:5','simulationDistance:5')
if($CandidateResourcePack){
 $pack=Get-Item -LiteralPath $CandidateResourcePack
 if($pack.Extension -ne '.zip'){throw 'Supply a version-appropriate presentation-only resource pack zip.'}
 $rp=Join-Path $game 'resourcepacks';New-Item -ItemType Directory -Path $rp|Out-Null
 Copy-Item -LiteralPath $pack.FullName -Destination (Join-Path $rp 'hub-candidate.zip')
 $options+='resourcePacks:["vanilla","mod_resources","mod/neoforge","mod/guideme","mod/ae2","mod/ae2lpt,ae2lightoptimizer","mod/ae2hubprobe","file/hub-candidate.zip"]'
 (Get-FileHash -Algorithm SHA256 -LiteralPath $pack.FullName).Hash|Out-File (Join-Path $evidence 'resource-pack-sha256.txt') -Encoding ascii
}
[IO.File]::WriteAllLines((Join-Path $game 'options.txt'),$options,[Text.UTF8Encoding]::new($false))
$env:GRADLE_USER_HOME=Join-Path $root ".gradle-user-home/$Generation"
$env:JAVA_HOME=Join-Path $env:USERPROFILE '.gradle/jdks/eclipse_adoptium-21-amd64-windows.2'
$j25=Join-Path $env:USERPROFILE '.gradle/jdks/eclipse_adoptium-25-amd64-windows.2'
$project=Join-Path $root "versions/neoforge-$Generation"
$visual=(-not $RunFunctionalChecks).ToString().ToLowerInvariant()
$extra=@()
if($CandidateResourcePack){$extra+="-Dae2hub.expectPack=true"}
if($OnlyProbes){$extra+=("-Dae2hub.onlyProbes="+($OnlyProbes -join ","))}
if($RingAfterUi){
 if(!$RunFunctionalChecks -or 'HubUiProbe' -notin $OnlyProbes -or !$FrozenProductionJar){throw 'RingAfterUi needs real HubUiProbe and an immutable production JAR.'}
 $extra+='-Dae2hub.ringAfterUi=true'
}
if($FastCpuProbe){
 if($Generation -ne "1.21.1" -or !$RunFunctionalChecks -or !$OnlyProbes -or ($OnlyProbes | Where-Object { $_ -notin @("HubTianshuProbe","HubSplitProbe") })){
    throw "FastCpuProbe is restricted to 1.21.1 CPU-only functional probes."
 }
 $extra+="-Dae2hub.fastCpuProbe=true"
}
if($ResumeLightFrom){
 if($CheckpointCpu -or $ResumeQaFrom -or $FastCpuProbe -or !$FrozenProductionJar -or $OnlyProbes.Count -ne 1 -or $OnlyProbes[0] -ne 'HubColdLightScene'){throw 'Use only the dedicated native light restart probe with the same frozen jar.'}
 python (Join-Path $PSScriptRoot 'qa_resume.py') (Get-Item -LiteralPath $ResumeLightFrom).FullName $evidence $FrozenProductionJar 'HubColdLightScene'
 if($LASTEXITCODE -ne 0){throw 'Light save copy failed provenance requirements'}
}
if($CheckpointCpu -or $ResumeQaFrom){
 if(($CheckpointCpu -and $ResumeQaFrom) -or !$FastCpuProbe -or !$FrozenProductionJar -or @($OnlyProbes).Count -notin @(1,2)){throw 'Restart requires one or two isolated CPU-only probes, identical frozen JAR and exactly one phase.'}
 if($ResumeQaFrom){
   $prior=(Get-Item -LiteralPath $ResumeQaFrom).FullName
   python (Join-Path $PSScriptRoot 'qa_resume.py') $prior $evidence $FrozenProductionJar ($OnlyProbes -join ",")
   if($LASTEXITCODE -ne 0){throw 'Checkpoint copy/compatibility verification failed'}
   $extra+=@('-Dae2hub.cpuRestart=resume',("-Dae2hub.resumeFromEvidence="+$prior))
 }else{$extra+='-Dae2hub.cpuRestart=checkpoint'}
}
if($FrozenProductionJar){$extra+=@("-x","compileJava","-x","processResources"); $extra+=("-Dae2hub.frozen="+(Get-Item -LiteralPath $FrozenProductionJar).FullName)}
& (Join-Path $project 'gradlew.bat') --project-dir $project "-Porg.gradle.java.installations.paths=$($env:JAVA_HOME),$j25" "-Dae2hub.evidence=$evidence" "-Dae2hub.visualsOnly=$visual" @extra -I (Join-Path $PSScriptRoot 'probe.init.gradle') --offline runClient --console=plain 2>&1| Tee-Object -FilePath (Join-Path $evidence 'launch.log')
exit $LASTEXITCODE
