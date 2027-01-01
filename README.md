# ZBS

마인크래프트 1대1~4대4 팀전, 또는 2~8명 개인전 라운드 총게임. 대기실의 `개인전으로` 버튼으로 바꾼다. 혼자면 움직이고 쏘는 봇 셋과 싸운다. 여럿이면 대기실의 `빈자리 봇` 버튼으로 봇을 끼운다. 팀전은 두 팀이 같은 인원(기본 3대3)이 되게 채우므로 1대2도, 모두 한 팀이 되어 봇과 싸우는 것도 된다. 개인전은 5명까지 채운다. 난이도(쉬움, 보통, 어려움)도 대기실에서 고른다. 보통과 어려움 봇은 사람처럼 증강을 쌓는다. 수치는 `config.yml`의 `bots`에 있다. 라운드마다 모두 같은 총을 무작위로 받고, 두 라운드마다(1, 3, 5…) 증강 카드 3장 중 하나를 골라 쌓는다. 간격은 `config.yml`의 `cards.every`. 5라운드를 먼저 이기면 끝난다.

서버는 Paper 플러그인, 접속하는 쪽은 Fabric 모드를 쓴다. 모드는 런처가 자동으로 받고 갱신한다. 모드가 없으면 10초 뒤 접속이 끊긴다.

이전 버전(오픈월드 생존)은 커밋 `e55d353`에 있다.

## 버전

- 서버: Paper **26.4** (build 71), Java **25**
- 클라이언트: 마인크래프트 자바 에디션 **26.4**. 26.4.1은 프로토콜 번호가 달라 바로 접속할 수 없다.

## 빌드

```bash
./gradlew build
```

`plugin/build/libs/ZBS-1.13.1.jar`를 서버의 `plugins/`에 넣는다.

클라이언트 모드와 모드팩은 따로 만든다. 총 모델과 텍스처는 모드 안에 들어간다.

```bash
./gradlew -p client build
```

```bash
python3 tools/build_modpack.py
```

플레이어용 실행기(윈도우 `ZBS.exe`)는 .NET SDK로 만든다. 위에서 나온 `build/ZBS.zip`을 안에 담는다.

```bash
dotnet publish launcher -c Release -o build/launcher
```

## 접속하는 쪽 설치

1. [`ZBS.exe`](download/ZBS.exe)를 더블클릭한다. 서명이 없어 윈도우가 "PC 보호" 창을 띄우면 추가 정보 → 실행.
2. 처음 한 번, 본인의 마인크래프트 계정(마이크로소프트)으로 로그인한다.
3. 게임이 켜진다. 다음부터는 바탕화면의 ZBS로 켜고, 모드는 켤 때마다 `modpack/`의 최신 파일로 맞춰진다.

실행기는 `%LOCALAPPDATA%\ZBS`에 휴대용 [Prism Launcher](https://prismlauncher.org/)를 받아 두고 ZBS 인스턴스를 켠다. 지우려면 그 폴더와 바탕화면 바로가기를 삭제한다. 맥과 리눅스는 Prism Launcher를 깔고 `build/ZBS.zip`을 끌어다 놓는다.

### 모드 업데이트 배포

1. `client/`나 `resourcepack/`을 고치고 `client/build.gradle.kts`의 `version`을 올린다. 통신 형식을 바꿨으면 `ModMessage.PROTOCOL`도 올리고 서버 플러그인을 함께 교체한다.
2. 모드와 모드팩을 다시 만들고 `modpack/`을 커밋한다.
3. 저장소 **기본 브랜치**에 올라가면 배포된다. 기본 브랜치를 바꿀 때는 새 브랜치에 `modpack/`이 있는지 먼저 확인한다.

## 서버 설정

- `server.properties`에 `allow-flight=true`가 있어야 한다. 없으면 2단 점프나 저중력을 쓰다가 접속이 끊길 수 있다.
- 여는 포트는 게임 포트(25565) 하나다.
- 맵 6개와 사격장은 첫 실행 때 전용 월드에 지어진다. 기존 월드는 건드리지 않는다.

## 조작

| 키 | 동작 |
|---|---|
| 좌클릭 / 우클릭 | 사격 / 조준 |
| 조준 중 Shift | 숨 참기(조준 흔들림이 멎는다) |
| R | 재장전 |
| 1 2 3 또는 클릭 | 증강 카드 고르기 |
| M | 대기실 창 (팀, 맵, 총 고르기, 준비) |
| Tab | 명단과 각자의 증강 |
| F, 그다음 Q C X Z G | 누르는 증강. 얻은 순서대로 키가 붙는다 |

키는 게임의 조작 설정에서 바꿀 수 있다.

## 명령 (op 전용)

| 명령 | 동작 |
|---|---|
| `/zbs start` | 준비를 기다리지 않고 시작 |
| `/zbs skip` | 지금 단계를 바로 끝냄 |
| `/zbs map <subway\|yard\|town\|sawmill\|mall\|quarry>` | 다음 경기 맵 |
| `/zbs gun <이름> [플레이어]` | 총 바꾸기. 라운드 중에는 모두의 총이 바뀐다 |
| `/zbs augment <이름> [플레이어\|bots]` | 증강 주기, 다시 치면 빼기. `bots`는 경기에 낀 봇 모두 |
| `/zbs heal [플레이어]` | 체력 채우기 |
| `/zbs mode <team\|solo>` | 다음 경기를 팀전이나 개인전으로 |
| `/zbs bots <off\|easy\|normal\|hard>` | 봇 난이도. `off`는 가만히 선 표적으로, 혼자일 때만 쓴다 |
| `/zbs fill <on\|off>` | 여럿이 할 때 빈자리를 봇으로 채우기 |
| `/zbs look <맵>` | 대기실에 있을 때 맵 둘러보기. 점프를 두 번 누르면 난다. 맵 이름을 빼면 사격장으로 돌아온다 |
| `/zbs reload` | 설정 다시 읽기. 오류가 있으면 이전 값을 유지하고 위치를 알려준다 |

## 구조

- `core/` — Paper에 의존하지 않는 규칙: 승패, 팀, 총 추첨, 카드 추첨, 자기장, 탄도, 반동, 통신 형식. 단위 테스트 대상.
- `plugin/` — Paper 연동. 모든 수치는 `src/main/resources/*.yml`에 있다. 맵은 `arena/build/`의 코드가 짓는다. 맵 코드를 고치면 `Arenas.EDITION`을 올려야 기존 서버에서도 다시 지어진다.
- `client/` — Fabric 모드. 입력, 반동, 조준 자세, 남이 총을 다루는 모습(`Bearers`, `Stance`), 화면을 맡고 명중과 탄약은 서버가 정한다. `core/`의 규칙을 같은 소스로 쓴다.
- `resourcepack/` — 총 모델. `tools/build_models.py`가 생성하므로 JSON을 직접 고치지 않는다. `tools/preview_models.py`로 게임 없이 확인한다.
- 화면 그림은 증강 카드가 `tools/build_cards.py`, 조준기가 `tools/build_reticles.py`, 전투 화면의 판과 총 실루엣이 `tools/build_hud.py`, 자기장 벽이 `tools/build_barrier.py`에서 나온다. 실루엣은 총 모델에서 뽑으므로 모델을 고치면 다시 돌린다.
- `launcher/` — 윈도우용 설치 겸 실행기. 담긴 인스턴스나 Prism 버전을 바꾸면 `ZBS.csproj`의 `Version`을 올려야 이미 깐 사람도 다시 설치된다.
- `modpack/` — 런처가 받아 가는 파일. `tools/build_modpack.py`가 생성한다.
