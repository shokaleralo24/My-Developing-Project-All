; RasVibe Windows installer: one Setup .exe, installs for the current user (no admin prompt)
#ifndef AppVersion
  #define AppVersion "2.0.1"
#endif
#ifndef SourceDir
  #define SourceDir "..\publish\RasVibe"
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
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir=..\output
OutputBaseFilename=RasVibe-Windows-Setup
SetupIconFile=..\src\RasVibe\Assets\icon.ico
UninstallDisplayIcon={app}\RasVibe.exe
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Shortcuts:"

[InstallDelete]
; old version files are replaced completely
Type: filesandordirs; Name: "{app}\libvlc"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\RasVibe"; Filename: "{app}\RasVibe.exe"
Name: "{group}\Uninstall RasVibe"; Filename: "{uninstallexe}"
Name: "{userdesktop}\RasVibe"; Filename: "{app}\RasVibe.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\RasVibe.exe"; Description: "Open RasVibe"; Flags: nowait postinstall skipifsilent
