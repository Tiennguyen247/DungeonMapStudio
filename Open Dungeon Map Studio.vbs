Option Explicit
Dim fso, shell, rootDir, jarPath, psCmd
Set fso = CreateObject("Scripting.FileSystemObject")
Set shell = CreateObject("WScript.Shell")

rootDir = fso.GetParentFolderName(WScript.ScriptFullName)
shell.CurrentDirectory = rootDir
jarPath = rootDir & "\out\dungeon-studio.jar"

If Not fso.FileExists(jarPath) Then
    psCmd = "powershell -NoProfile -ExecutionPolicy Bypass -File """ & rootDir & "\build-jar.ps1"""
    shell.Run psCmd, 0, True
End If

If fso.FileExists(jarPath) Then
    shell.Run "javaw.exe -jar """ & jarPath & """", 0, False
Else
    MsgBox "Failed to build out\dungeon-studio.jar. Run .\build-jar.ps1 in PowerShell to inspect errors.", vbCritical, "Dungeon Map Studio"
End If