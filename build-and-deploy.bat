@echo off
REM ================================================================
REM 互不侵犯条约 (NPA) 插件 - 构建与部署脚本
REM ================================================================
REM 使用方法：双击本脚本即可完成构建和部署
REM ================================================================

setlocal

set PLUGIN_DIR=D:\rw\NonAggressionTreaty
set SERVER_DIR=D:\rw\CNKD.NEXT.2.0.9
set PLUGINS_DIR=%SERVER_DIR%\plugins
set DATA_PLUGINS_DIR=%SERVER_DIR%\data\plugins
set TOOLS_DIR=%PLUGIN_DIR%\tools
set BUILD_DIR=%PLUGIN_DIR%\build
set CLASSES_DIR=%BUILD_DIR%\classes\kotlin\main
set JAR_STAGE=%BUILD_DIR%\jar
set JAR_OUTPUT=%BUILD_DIR%\libs\NonAggressionTreaty.jar

echo ================================================
echo  互不侵犯条约 (NPA) 插件 - 构建部署
echo ================================================
echo.

REM ---------- 1. 检查 Java ----------
where java >nul 2>nul
if errorlevel 1 (
    echo [错误] 未检测到 Java，请先安装 JDK 8+
    pause
    exit /b 1
)
echo [信息] 检测到 Java

REM ---------- 2. 准备工具 ----------
if not exist %TOOLS_DIR% mkdir %TOOLS_DIR%

set KOTLINC_JAR=C:\Users\15403\.gradle\caches\modules-2\files-2.1\org.jetbrains.kotlin\kotlin-compiler-embeddable\2.0.0\1de310de3446414381282ffc46c3ed3919a4d1da\kotlin-compiler-embeddable-2.0.0.jar
if not exist "%KOTLINC_JAR%" (
    echo [错误] 找不到 Kotlin 编译器，请先安装 Kotlin 2.0.0
    pause
    exit /b 1
)

set STDLIB_JAR=C:\Users\15403\.gradle\caches\modules-2\files-2.1\org.jetbrains.kotlin\kotlin-stdlib\1.8.10\6d5560a229477df9406943d5feda5618e98eb64c\kotlin-stdlib-1.8.10.jar
if not exist "%STDLIB_JAR%" (
    echo [错误] 找不到 Kotlin 标准库
    pause
    exit /b 1
)

set REFLECT_JAR=C:\Users\15403\.gradle\caches\modules-2\files-2.1\org.jetbrains.kotlin\kotlin-reflect\1.8.10\1e90b778ea4669b6bcbfaca57313665ddd804779\kotlin-reflect-1.8.10.jar
if not exist "%REFLECT_JAR%" (
    echo [错误] 找不到 Kotlin reflect 库
    pause
    exit /b 1
)

set TROVE_JAR=%TOOLS_DIR%\trove4j-old.jar
if not exist "%TROVE_JAR%" (
    echo [信息] 下载 trove4j 依赖...
    cd /d %TOOLS_DIR%
    curl -L -o trove4j-old.jar "https://repo1.maven.org/maven2/org/jetbrains/trove4j/trove4j/20160824/trove4j-20160824.jar"
    cd /d %PLUGIN_DIR%
)

set ANN_JAR=%TOOLS_DIR%\annotations.jar
if not exist "%ANN_JAR%" (
    echo [信息] 下载 annotations 依赖...
    cd /d %TOOLS_DIR%
    curl -L -o annotations.jar "https://repo1.maven.org/maven2/org/jetbrains/annotations/17.0.0/annotations-17.0.0.jar"
    cd /d %PLUGIN_DIR%
)

set SERVER_JAR=%SERVER_DIR%\Server-All.jar
if not exist "%SERVER_JAR%" (
    echo [错误] 找不到 Server-All.jar
    pause
    exit /b 1
)

REM ---------- 3. 构建类路径 ----------
set "CP=%KOTLINC_JAR%;%STDLIB_JAR%;%REFLECT_JAR%;%TROVE_JAR%;%ANN_JAR%"
set "COMPILE_CP=%SERVER_JAR%;%STDLIB_JAR%;%REFLECT_JAR%;%TROVE_JAR%;%ANN_JAR%"

REM ---------- 4. 清理旧构建 ----------
if exist %BUILD_DIR% rmdir /s /q %BUILD_DIR%
mkdir %CLASSES_DIR%

REM ---------- 5. 编译 ----------
echo.
echo [1/3] 正在编译 Kotlin 源码...
cd /d %PLUGIN_DIR%
java -cp "%CP%" ^
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler ^
    -no-stdlib ^
    -cp "%COMPILE_CP%" ^
    -jvm-target 11 ^
    -d %CLASSES_DIR% ^
    src\main\kotlin\com\example\treaty\TreatyManager.kt ^
    src\main\kotlin\com\example\treaty\TreatyCommand.kt ^
    src\main\kotlin\com\example\treaty\TreatyPlugin.kt ^
    src\main\kotlin\com\example\treaty\TreatyTask.kt

if errorlevel 1 (
    echo [错误] 编译失败
    pause
    exit /b 1
)
echo       编译成功！

REM ---------- 6. 打包 JAR ----------
echo.
echo [2/3] 正在打包 JAR...
mkdir %JAR_STAGE%
mkdir %JAR_STAGE%\META-INF 2>nul
xcopy /e /y /i %CLASSES_DIR%\* %JAR_STAGE%\ >nul
copy /y src\main\resources\plugin.json %JAR_STAGE%\plugin.json >nul
mkdir %BUILD_DIR%\libs 2>nul

cd /d %JAR_STAGE%
jar cf %JAR_OUTPUT% .
if errorlevel 1 (
    echo [错误] 打包失败
    pause
    exit /b 1
)
cd /d %PLUGIN_DIR%
echo       打包成功：%JAR_OUTPUT%

REM ---------- 7. 部署 ----------
echo.
echo [3/3] 正在部署到服务端...
if not exist %PLUGINS_DIR% mkdir %PLUGINS_DIR%
if not exist %DATA_PLUGINS_DIR% mkdir %DATA_PLUGINS_DIR%
copy /y %JAR_OUTPUT% %PLUGINS_DIR%\NonAggressionTreaty.jar >nul
copy /y %JAR_OUTPUT% %DATA_PLUGINS_DIR%\NonAggressionTreaty.jar >nul
echo       部署成功！

echo.
echo ================================================
echo  完成！插件已部署到：
echo    %PLUGINS_DIR%\NonAggressionTreaty.jar
echo    %DATA_PLUGINS_DIR%\NonAggressionTreaty.jar
echo ================================================
echo.
echo  请重启服务端以加载插件。
echo.

endlocal
