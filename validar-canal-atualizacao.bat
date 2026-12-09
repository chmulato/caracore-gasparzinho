@echo off
setlocal EnableDelayedExpansion
REM ============================================================================
REM Portao do canal de atualizacao assinado do Gasparzinho (Ed25519).
REM
REM Roda nesta ordem, sem celular, sem Gradle e sem rede:
REM   [1/5] os testes do canal na maquina (javac + JUnitCore);
REM   [2/5] fail-closed do assinador: chave ausente e par de branco divergente,
REM         os dois com codigo de saida 2 e sem gravar nenhum latest.json;
REM   [3/5] a variante: assinar com um par de branco, o verificador do app
REM         aceitar e o mesmo arquivo recusado pelo pin embutido na arvore;
REM   [4/5] a mescla no manifesto publicado: os assets do computador sobrevivem
REM         e o arquivo sai na forma que a casa ja publica;
REM   [5/5] apagar a materia de branco, inclusive os pares de chave.
REM
REM A materia de branco vive em build\, barrado pelo .gitignore. Este portao nao
REM publica nada, nao cria tag, nao fala com Railway e nao le o cofre do dono: a
REM chave da casa nunca e aberta aqui, e o que o portao confere e a publica que o
REM app ja embute em ManifestoDoCanal.
REM
REM Codigo de saida: 0 = portao verde, 1 = portao vermelho.
REM ============================================================================

cd /d "%~dp0"

set "ASSINADOR=ferramentas\assinar_manifesto_do_canal.py"
set "BANCADA=build\canal-portao"
set "PONTOS=build\canal"
set "M=src\main\java\br\com\caracore\pdv\sms"
set "T=src\test\java\br\com\caracore\pdv\sms"
set "RECURSOS=src\test\resources"
set "INSTANTE=2026-12-09T21:39:57Z"
set "PASSO="

echo.
echo === Portao do canal de atualizacao do Gasparzinho ===
echo.

REM ------------------------------------------------------------- ferramentas
set "PASSO=ferramentas"
for %%f in (python openssl javac java) do (
    where %%f >nul 2>&1
    set "RC=!ERRORLEVEL!"
    if !RC! neq 0 goto :fim_falha
    echo [OK] ferramenta: %%f
)

set "CACHE=%USERPROFILE%\.gradle\caches\modules-2\files-2.1"
if not exist "%CACHE%" goto :fim_falha
set "JAR_JSON="
for /f "delims=" %%i in ('dir /s /b /o:n "%CACHE%\org.json\json\*json-*.jar" 2^>nul') do set "JAR_JSON=%%i"
set "JAR_JUNIT="
for /f "delims=" %%i in ('dir /s /b /o:n "%CACHE%\junit\junit\*junit-4*.jar" 2^>nul') do set "JAR_JUNIT=%%i"
set "JAR_HAMCREST="
for /f "delims=" %%i in ('dir /s /b /o:n "%CACHE%\org.hamcrest\hamcrest-core\*hamcrest-core-1.3.jar" 2^>nul') do set "JAR_HAMCREST=%%i"
if not defined JAR_HAMCREST for /f "delims=" %%i in ('dir /s /b /o:n "%CACHE%\org.hamcrest\hamcrest-core\*hamcrest-core-*.jar" 2^>nul') do set "JAR_HAMCREST=%%i"
for %%v in (JAR_JSON JAR_JUNIT JAR_HAMCREST) do (
    if not defined %%v goto :fim_falha
)
echo [OK] frasco org.json    = !JAR_JSON!
echo [OK] frasco junit       = !JAR_JUNIT!
echo [OK] frasco hamcrest    = !JAR_HAMCREST!
set "FRASCOS=!JAR_JSON!;!JAR_JUNIT!;!JAR_HAMCREST!"

REM ----------------------------------------------------------- bancada limpa
if not exist "build" mkdir "build"
if exist "%BANCADA%" rmdir /s /q "%BANCADA%"
if exist "%PONTOS%" rmdir /s /q "%PONTOS%"
mkdir "%BANCADA%"

REM O fixture do apk leva o nome canonico que o build.gradle exige, porque o
REM assinador recusa qualquer outro nome por construcao. Ele tem forma, nao e
REM pacote de verdade: o portao confere o caminho do assinador, nao o download.
set "VN="
for /f "tokens=2 delims='" %%v in ('findstr /c:"versionName '" build.gradle') do set "VN=%%v"
if not defined VN goto :fim_falha
set "FIXTURE=%BANCADA%\pdv-sms-enviar-%VN%-release.apk"
python -c "import sys; open(sys.argv[1],'wb').write(bytes([65])*4096)" "%FIXTURE%"
if not exist "%FIXTURE%" goto :fim_falha
echo [OK] fixture do apk: pdv-sms-enviar-%VN%-release.apk (4096 B, so forma)

set "P1=%BANCADA%\chave-de-branco-1.pem"
set "P2=%BANCADA%\chave-de-branco-2.pem"
openssl genpkey -algorithm ED25519 -out "%P1%" >nul 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
openssl genpkey -algorithm ED25519 -out "%P2%" >nul 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
echo [OK] dois pares de branco gerados (vao embora no passo 5)

REM --------------------------------------------------------- [1/5] testes
set "PASSO=testes do canal"
echo.
echo [1/5] testes do canal na maquina (sem celular, sem Gradle, sem rede)
javac -encoding UTF-8 -nowarn -d "%BANCADA%\classes" -cp "!FRASCOS!" ^
 "%M%\B64.java" "%M%\Ed25519Puro.java" "%M%\PortaoDeHost.java" "%M%\ManifestoDoCanal.java" ^
 "%M%\ClienteDeCanal.java" "%M%\TransporteDoCanal.java" "%M%\DescarregaApk.java" ^
 "%M%\MemoriaDoCanal.java" "%M%\NumeroDaVersao.java" "%M%\ChaveValor.java" ^
 "%M%\ImapClient.java" "%M%\SmtpClient.java" > "%BANCADA%\javac-nucleo.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
echo [OK] nucleo do canal compilado (12 arquivos)
javac -encoding UTF-8 -nowarn -d "%BANCADA%\testes" -cp "!FRASCOS!;%BANCADA%\classes" ^
 "%T%\Bancada.java" "%T%\CanalDeTeste.java" "%T%\ManifestoDoCanalTest.java" ^
 "%T%\PortaoDeHostTest.java" "%T%\Ed25519PuroTest.java" "%T%\ClienteDeCanalTest.java" ^
 "%T%\TransporteDoCanalTest.java" "%T%\DescarregaApkTest.java" > "%BANCADA%\javac-testes.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
java -cp "!FRASCOS!;%BANCADA%\classes;%BANCADA%\testes;%RECURSOS%" org.junit.runner.JUnitCore ^
 br.com.caracore.pdv.sms.ManifestoDoCanalTest br.com.caracore.pdv.sms.PortaoDeHostTest ^
 br.com.caracore.pdv.sms.Ed25519PuroTest br.com.caracore.pdv.sms.ClienteDeCanalTest ^
 br.com.caracore.pdv.sms.TransporteDoCanalTest br.com.caracore.pdv.sms.DescarregaApkTest ^
 > "%BANCADA%\junit.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
findstr /c:"Tests run:" "%BANCADA%\junit.log" >nul 2>&1
if not errorlevel 1 goto :fim_falha
set "LINHA="
for /f "tokens=* delims=" %%l in ('findstr /c:"OK (" "%BANCADA%\junit.log"') do set "LINHA=%%l"
if not defined LINHA goto :fim_falha
echo [OK] !LINHA!

REM ------------------------------------------------------- [2/5] fail-closed
set "PASSO=fail-closed"
echo.
echo [2/5] fail-closed do assinador: chave ausente e par de branco divergente
set "GASPARZINHO_CHANNEL_KEY_PATH=%BANCADA%\chave-que-nao-existe.pem"
python "%ASSINADOR%" --apk "%FIXTURE%" --published-at %INSTANTE% ^
 --saida "%BANCADA%\nao-deve-existir.json" > "%BANCADA%\p1-ausente.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="2" goto :fim_falha
findstr /c:"chave do canal nao esta disponivel" "%BANCADA%\p1-ausente.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"chave-que-nao-existe.pem" "%BANCADA%\p1-ausente.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"GASPARZINHO_CHANNEL_KEY_PATH" "%BANCADA%\p1-ausente.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
REM tem de parar antes de gravar: o cabecalho 5/6 sai antes da guarda, entao o
REM que prova o fail-closed e a ausencia do passo 6/6 e da propria assinatura
findstr /c:"[6/6]" "%BANCADA%\p1-ausente.log" >nul 2>&1
if not errorlevel 1 goto :fim_falha
if exist "%PONTOS%\assinatura.bin" goto :fim_falha
if exist "%BANCADA%\nao-deve-existir.json" goto :fim_falha
echo [OK] chave ausente: saida 2 pela mensagem da chave, o caminho veio da variavel do ambiente, nada assinado nem gravado
set "GASPARZINHO_CHANNEL_KEY_PATH="
python "%ASSINADOR%" --apk "%FIXTURE%" --chave "%P2%" --published-at %INSTANTE% ^
 --saida "%BANCADA%\nao-deve-existir.json" > "%BANCADA%\p2-divergente.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="2" goto :fim_falha
findstr /c:"nao e a chave da casa" "%BANCADA%\p2-divergente.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"[6/6]" "%BANCADA%\p2-divergente.log" >nul 2>&1
if not errorlevel 1 goto :fim_falha
if exist "%PONTOS%\assinatura.bin" goto :fim_falha
if exist "%BANCADA%\nao-deve-existir.json" goto :fim_falha
echo [OK] par de branco divergente: saida 2, nada assinado nem gravado

REM ---------------------------------------------------------- [3/5] variante
set "PASSO=variante"
echo.
echo [3/5] variante: par de branco assinado, aceito pelo app e recusado pelo pin da arvore
openssl pkey -in "%P1%" -pubout -out "%BANCADA%\chave-de-branco-1.pub.pem" >nul 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
python "%ASSINADOR%" --apk "%FIXTURE%" --chave "%P1%" ^
 --publica-esperada "%BANCADA%\chave-de-branco-1.pub.pem" ^
 --published-at %INSTANTE% --notas "portao do canal" ^
 --saida "%BANCADA%\latest-variante.json" > "%BANCADA%\p3-variante.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
findstr /c:"[ok] o verificador do app aceitou o manifesto" "%BANCADA%\p3-variante.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"[ok] gravado:" "%BANCADA%\p3-variante.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"pdv-sms-enviar-%VN%-release.apk" "%BANCADA%\p3-variante.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
REM sem --mesclar o assinador tem de avisar que os assets do computador sairiam
findstr /c:"apagaria os assets do computador" "%BANCADA%\p3-variante.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
echo [OK] contrato lido da arvore e regras do app conferidas pelo assinador:
findstr /c:"appId" /c:"canal  " /c:"pacote" /c:"teto do corpo" /c:"versionCode" /c:"nome canonico" "%BANCADA%\p3-variante.log"
python "%ASSINADOR%" --conferir "%BANCADA%\latest-variante.json" > "%BANCADA%\p4-pin.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="1" goto :fim_falha
findstr /c:"assinatura do manifesto nao confere" "%BANCADA%\p4-pin.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
echo [OK] o mesmo arquivo, conferido com o pin da arvore, foi recusado

REM ------------------------------------------------- [4/5] mescla e metadados
set "PASSO=mescla e metadados"
echo.
echo [4/5] mescla no manifesto publicado e forma do arquivo
python "%ASSINADOR%" --apk "%FIXTURE%" --chave "%P1%" ^
 --publica-esperada "%BANCADA%\chave-de-branco-1.pub.pem" --notas "portao do canal" ^
 --mesclar "%RECURSOS%\canal\latest-174.json" ^
 --saida "%BANCADA%\latest-mesclado.json" > "%BANCADA%\p5-mescla.log" 2>&1
set "RC=!ERRORLEVEL!"
if not "!RC!"=="0" goto :fim_falha
findstr /c:"sobreviveram na mesma ordem" "%BANCADA%\p5-mescla.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"[ok] o verificador do app aceitou o manifesto" "%BANCADA%\p5-mescla.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
findstr /c:"[aviso] o manifesto anuncia a versao" "%BANCADA%\p5-mescla.log" >nul 2>&1
if errorlevel 1 goto :fim_falha
echo [OK] os assets do computador sobreviveram e o envelope saiu na ordem publicada

REM ----------------------------------------------------------- [5/5] limpeza
set "PASSO=limpeza"
echo.
echo [5/5] apagando a materia de branco
if exist "%BANCADA%" rmdir /s /q "%BANCADA%"
if exist "%PONTOS%" rmdir /s /q "%PONTOS%"
if exist "%BANCADA%" goto :fim_falha
if exist "%PONTOS%" goto :fim_falha
echo [OK] nada de branco sobrou: nem par de chave, nem fixture, nem manifesto
echo.
echo === Portao verde: o canal do Gasparzinho fecha com o contrato da arvore ===
echo     Nada foi publicado, nenhuma tag foi criada e o cofre do dono nao foi lido.
exit /b 0

REM ------------------------------------------------------------------ vermelho
:fim_falha
REM No vermelho tambem sai o material sensivel; os logs ficam para leitura.
del /q "%BANCADA%\chave-de-branco-*.pem" >nul 2>&1
echo.
echo [FALHA] portao vermelho no passo: !PASSO!
if defined PASSO echo         (veja tambem os logs em %BANCADA%)
for %%l in ("%BANCADA%\*.log") do (
    echo --- %%~nxl ---
    type "%%l"
)
exit /b 1
