@echo off
setlocal EnableExtensions DisableDelayedExpansion
pushd "%~dp0" || exit /b 1

set "VM_JAVAC=javac.exe"
set "VM_JAVA=java.exe"
if not defined JAVA_HOME goto :find_javac
if not exist "%JAVA_HOME%\bin\javac.exe" goto :find_javac
set "VM_JAVAC=%JAVA_HOME%\bin\javac.exe"
set "VM_JAVA=%JAVA_HOME%\bin\java.exe"
goto :compile

:find_javac
where.exe javac.exe >nul 2>&1
if not errorlevel 1 goto :compile
echo JDK 17 or newer is required. Set JAVA_HOME or add the JDK bin folder to PATH. 1>&2
goto :failed

:compile
if not exist "target\demo-classes\" mkdir "target\demo-classes"
"%VM_JAVAC%" --release 17 -encoding UTF-8 -d "target\demo-classes" -sourcepath "src\main\java" "src\main\java\edu\team\cpuscheduler\Main.java"
if errorlevel 1 goto :failed
"%VM_JAVA%" -cp "target\demo-classes" edu.team.cpuscheduler.Main %*
set "VM_EXIT=%ERRORLEVEL%"
popd
exit /b %VM_EXIT%

:failed
popd
exit /b 1
