[Setup]
AppName=NEXUS Receiver
AppVersion=3.0.0
AppPublisher=NEXUS Controller
DefaultDirName={autopf}\NEXUS Controller\Receiver
DefaultGroupName=NEXUS Controller
SetupIconFile=..\Assets\nexus.ico
OutputDir=..\..\..\dist\windows
OutputBaseFilename=NEXUS-Receiver-Setup-3.0.0-x64
Compression=lzma2
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
PrivilegesRequired=admin

[Files]
Source: "..\..\..\dist\windows\NexusReceiver\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\NEXUS Receiver"; Filename: "{app}\NexusReceiver.exe"
Name: "{autodesktop}\NEXUS Receiver"; Filename: "{app}\NexusReceiver.exe"; Tasks: desktopicon

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Additional icons:"
Name: "firewall"; Description: "Add Windows Firewall inbound rule for local LAN WebSocket port 47890"; GroupDescription: "Networking:"

[Run]
Filename: "netsh"; Parameters: "advfirewall firewall add rule name=""NEXUS Receiver LAN"" dir=in action=allow protocol=TCP localport=47890 profile=any"; Flags: runhidden; Tasks: firewall
Filename: "{app}\NexusReceiver.exe"; Description: "Launch NEXUS Receiver"; Flags: nowait postinstall skipifsilent
