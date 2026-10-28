#define MyAppName "小强桌面宠物"
#define MyAppVersion "2.19.13"
#define MyAppPublisher "小强"
#define MyAppExeName "XiaoQiangPet.exe"

[Setup]
AppId={{D752389A-6CD9-47E0-BE2D-B5591F0E4231}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
CreateUninstallRegKey=yes
UninstallDisplayName={#MyAppName} {#MyAppVersion}
SetupLogging=yes
AppPublisher={#MyAppPublisher}
DefaultDirName={localappdata}\Programs\XiaoQiangPet
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir=.\package-21913
#ifdef SAFETY_SELFTEST
OutputBaseFilename=Installer-Safety-SelfTest
#else
OutputBaseFilename=XiaoQiangPet-Setup-2.19.13-HindGait-Candidate
#endif
SetupIconFile=E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets\xiaoqiang.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "chinesesimp"; MessagesFile: "compiler:Languages\ChineseSimplified.isl"

[Files]
#ifndef SAFETY_SELFTEST
Source: "publish-21913-ready\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
#endif

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{group}\召回桌宠到主屏幕"; Filename: "{app}\{#MyAppExeName}"; Parameters: "--recall"
Name: "{userdesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Tasks]
Name: "desktopicon"; Description: "创建桌面快捷方式"; GroupDescription: "附加快捷方式："; Flags: unchecked
Name: "clearlocal"; Description: "清除旧本地记录（先完整备份；需再次确认）：{localappdata}\XiaoQiangPet"; GroupDescription: "仅首次手动安装可选，包含本地游戏进度、设置及聊天记录，不删除云端账号："; Check: CanOfferClear

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "启动{#MyAppName}"; Flags: nowait postinstall skipifsilent

[Code]
var
  ExistingInstallation: Boolean;

function ResetAllowed(Installed, Silent, InApp, CustomData: Boolean): Boolean;
begin
  Result := (not Installed) and (not Silent) and (not InApp) and (not CustomData);
end;

function PreserveOldData(Source, Backup: String): Boolean;
begin
  Result := False;
  if DirExists(Backup) then exit;
  Result := RenameFile(Source, Backup);
end;

function CanOfferClear: Boolean;
begin
  Result := ResetAllowed(ExistingInstallation, WizardSilent,
    ExpandConstant('{param:INAPPUPDATE|0}') = '1', GetEnv('XIAOQIANG_DATA_DIR') <> '');
end;

function InitializeSetup: Boolean;
#ifdef SAFETY_SELFTEST
var
  TestRoot, Source, Backup: String;
  Contents: AnsiString;
  Passed: Boolean;
#endif
begin
#ifdef SAFETY_SELFTEST
  Passed := ResetAllowed(False, False, False, False) and
    (not ResetAllowed(True, False, False, False)) and
    (not ResetAllowed(False, True, False, False)) and
    (not ResetAllowed(False, False, True, False)) and
    (not ResetAllowed(False, False, False, True));
  TestRoot := ExpandConstant('{tmp}\reset-fixture');
  Source := TestRoot + '\original';
  Backup := TestRoot + '\backup';
  ForceDirectories(Source);
  SaveStringToFile(Source + '\unsynced.json', 'keep-unsynced-progress', False);
  Passed := Passed and PreserveOldData(Source, Backup);
  Passed := Passed and LoadStringFromFile(Backup + '\unsynced.json', Contents);
  Passed := Passed and (Contents = 'keep-unsynced-progress');
  ForceDirectories(Source);
  SaveStringToFile(Source + '\unsynced.json', 'new-progress', False);
  Passed := Passed and (not PreserveOldData(Source, Backup));
  Passed := Passed and FileExists(Source + '\unsynced.json');
  if Passed then Log('INSTALLER_SAFETY_PASS') else Log('INSTALLER_SAFETY_FAIL');
  Result := False;
  exit;
#endif
  ExistingInstallation :=
    RegKeyExists(HKCU, 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1') or
    RegKeyExists(HKLM, 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1') or
    FileExists(ExpandConstant('{localappdata}\Programs\XiaoQiangPet\XiaoQiangPet.exe'));
  Result := True;
end;

procedure LogRegistrationValue(FieldName, Expected: String);
var
  Actual: String;
begin
  if RegQueryStringValue(HKCU,
    'Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1', FieldName, Actual) then
  begin
    Log('REGISTRATION_READBACK ' + FieldName + ' expected=[' + Expected + '] actual=[' + Actual + ']');
    if CompareText(Actual, Expected) <> 0 then
      Log('REGISTRATION_READBACK_MISMATCH ' + FieldName);
  end
  else Log('REGISTRATION_READBACK_MISSING ' + FieldName);
end;

procedure LogRegistrationSnapshot(Stage: String);
begin
  { Read only in this installer's context; independent post-exit audit is still required. }
  Log('REGISTRATION_READBACK_BEGIN ' + Stage + ' build={#MyAppVersion}');
  LogRegistrationValue('DisplayName', '{#MyAppName} {#MyAppVersion}');
  LogRegistrationValue('DisplayVersion', '{#MyAppVersion}');
  LogRegistrationValue('InstallDate', GetDateTimeString('yyyymmdd', '-', ':'));
  LogRegistrationValue('InstallLocation', AddBackslash(ExpandConstant('{app}')));
  Log('REGISTRATION_READBACK_END ' + Stage);
end;

procedure CurStepChanged(CurStep: TSetupStep);
var
  Source, Backup: String;
begin
  if CurStep = ssPostInstall then LogRegistrationSnapshot('ssPostInstall');
  if CurStep = ssDone then LogRegistrationSnapshot('ssDone');
  { Move the complete data folder only after successful installation.
    Keeping it beside the original preserves unsynced progress and old backups. }
  if (CurStep = ssPostInstall) and CanOfferClear and WizardIsTaskSelected('clearlocal') then
  begin
    Source := ExpandConstant('{localappdata}\XiaoQiangPet');
    if not DirExists(Source) then exit;
    Backup := Source + '-before-reset-' + GetDateTimeString('yyyymmdd-hhnnss', '-', ':');
    if MsgBox('确认清除旧本地记录？' + #13#10 + Source + #13#10 +
      '游戏进度、宠物成长、设置和聊天记录将从新环境重新开始。' + #13#10 +
      '所有原文件（包括未同步存档及备份）先整体保留到：' + #13#10 + Backup + #13#10 +
      '云端账号与凭据不会删除。选择“否”可保留现有记录。',
      mbConfirmation, MB_YESNO or MB_DEFBUTTON2) <> IDYES then exit;
    if not PreserveOldData(Source, Backup) then
      MsgBox('无法安全备份，已取消清理，原记录保持不变。', mbInformation, MB_OK);
  end;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  { Also protect a portable or unregistered install in the selected directory. }
  if FileExists(ExpandConstant('{app}\{#MyAppExeName}')) then
    ExistingInstallation := True;
  Result := '';
end;
