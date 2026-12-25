; RasVibe Windows installer: one Setup .exe for Windows 7 SP1, 8, 8.1, 10 and 11 (32-bit and 64-bit).
; Installs for the current user (no admin prompt). The right app build and the right mpv
; video engine are picked on the user's PC:
;   64-bit Windows 10/11  -> x64 app + current libmpv
;   64-bit Windows 7/8/8.1 -> x64 app + Windows 7 libmpv (last build that runs there)
;   32-bit Windows         -> x86 app + Windows 7 libmpv (32-bit)
#ifndef AppVersion
  #define AppVersion "2.1.0"
#endif
#ifndef SourceDir
  #define SourceDir "..\publish"
#endif

[Setup]
AppId={{7B3E6C2A-5D1F-4C8B-9A4E-3F2B1C0D9E71}
AppName=RasVibe
AppVersion={#AppVersion}
AppVerName=RasVibe {#AppVersion}
AppPublisher=RasVibe
AppPublisherURL=https://rasvibe.xyz/
DefaultDirName={localappdata}\Programs\RasVibe
DefaultGroupName=RasVibe
DisableProgramGroupPage=yes
DisableDirPage=yes
PrivilegesRequired=lowest
MinVersion=6.1sp1
ArchitecturesAllowed=x86compatible x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir=..\output
OutputBaseFilename=RasVibe-Windows-Setup
SetupIconFile=..\src\RasVibe\Assets\icon.ico
UninstallDisplayIcon={app}\RasVibe.exe
Compression=lzma2/ultra64
SolidCompression=yes
LZMAUseSeparateProcess=yes
WizardStyle=modern
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Shortcuts:"

[InstallDelete]
; old version files are replaced completely (old LibVLC player and .NET 8 files)
Type: filesandordirs; Name: "{app}\libvlc"
Type: files; Name: "{app}\*.dll"
Type: files; Name: "{app}\*.json"

[Files]
; app
Source: "{#SourceDir}\x64\*"; DestDir: "{app}"; Check: Is64BitInstallMode; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#SourceDir}\x86\*"; DestDir: "{app}"; Check: not Is64BitInstallMode; Flags: ignoreversion recursesubdirs createallsubdirs
; mpv video engine (always installed as libmpv-2.dll next to RasVibe.exe)
Source: "{#SourceDir}\mpv\x64\libmpv-2.dll"; DestDir: "{app}"; Check: Is64BitInstallMode and IsWin10OrLater; Flags: ignoreversion
Source: "{#SourceDir}\mpv\x64-win7\libmpv-2.dll"; DestDir: "{app}"; Check: Is64BitInstallMode and not IsWin10OrLater; Flags: ignoreversion
Source: "{#SourceDir}\mpv\x86-win7\libmpv-2.dll"; DestDir: "{app}"; Check: not Is64BitInstallMode; Flags: ignoreversion

[Icons]
Name: "{group}\RasVibe"; Filename: "{app}\RasVibe.exe"
Name: "{group}\Uninstall RasVibe"; Filename: "{uninstallexe}"
Name: "{userdesktop}\RasVibe"; Filename: "{app}\RasVibe.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\RasVibe.exe"; Description: "Open RasVibe"; Flags: nowait postinstall skipifsilent

[Code]
function IsWin10OrLater: Boolean;
var
  V: TWindowsVersion;
begin
  GetWindowsVersionEx(V);
  { current mpv needs Windows 10 1607 (build 14393) or later }
  Result := (V.Major >= 10) and (V.Build >= 14393);
end;
