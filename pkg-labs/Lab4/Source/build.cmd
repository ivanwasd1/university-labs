@echo off
cd /d "%~dp0"
"%WINDIR%\Microsoft.NET\Framework\v4.0.30319\csc.exe" /nologo /codepage:65001 /target:winexe /platform:x86 /optimize+ /out:..\RasterLab.exe *.cs
if errorlevel 1 pause
