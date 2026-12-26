# ZBS

지하 전철이 다니는 무너진 도시에서 소음과 자원을 관리하는 생존 서버. 서버는 Paper 플러그인과 리소스팩, 접속하는 쪽은 사격 조작을 맡는 작은 Fabric 모드를 쓴다. 모드는 런처가 자동으로 받고 갱신한다.

설계 기준은 [docs/DAYZ_METRO_MASTER_SPEC.md](docs/DAYZ_METRO_MASTER_SPEC.md). 현재 **Phase 1(코어 플레이어블)** 단계다.

## 버전

- 서버: Paper **26.4** (build 71), Java **25**
- 클라이언트: 마인크래프트 자바 에디션 **26.4**. 26.4.1은 프로토콜 번호가 달라 이 서버에 바로 접속할 수 없다.

Paper 26.x는 Java 25 이상이 필요하다.

## 빌드

```bash
./gradlew build
```

`plugin/build/libs/ZBS-0.1.0.jar`를 서버의 `plugins/`에 넣는다. 리소스팩은 이 파일 안에 들어 있다.

클라이언트 모드와 모드팩은 따로 만든다.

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

1. `ZBS.exe`를 더블클릭한다. 서명이 없어 윈도우가 "PC 보호" 창을 띄우면 추가 정보 → 실행.
2. 처음 한 번, 본인의 마인크래프트 계정(마이크로소프트)으로 로그인한다.
3. 게임이 켜진다. 다음부터는 바탕화면의 ZBS로 켜고, 모드는 켤 때마다 `modpack/`의 최신 파일로 맞춰진다.

실행기는 `%LOCALAPPDATA%\ZBS`에 휴대용 [Prism Launcher](https://prismlauncher.org/)를 받아 두고 ZBS 인스턴스를 켠다. 지우려면 그 폴더와 바탕화면 바로가기를 삭제한다. 맥과 리눅스는 Prism Launcher를 깔고 `build/ZBS.zip`을 끌어다 놓는다.

### 모드 업데이트 배포

1. `client/`를 고치고 `client/build.gradle.kts`의 `version`을 올린다. 통신 형식을 바꿨으면 `ModMessage.PROTOCOL`도 올리고 서버 플러그인을 함께 교체한다.
2. 위의 두 명령을 실행하고 `modpack/`을 커밋한다.
3. 저장소 **기본 브랜치**에 올라가면 배포된다. 기본 브랜치를 바꿀 때는 새 브랜치에 `modpack/`이 있는지 먼저 확인한다.

## 서버 설정

- 플러그인이 리소스팩을 직접 내려주므로 게임 포트(25565) 외에 **TCP 25580**도 열어야 한다. 포트와 주소는 `plugins/ZBS/config.yml`의 `resource-pack`에서 바꾼다.
- `server.properties`의 `white-list` 값을 확인한다. `true`면 등록한 사람만 들어올 수 있다.

## 해보기

1. 서버 콘솔에서 `op <이름>`
2. 게임에서 `/zbs test [coast|town|station]` — 전용 월드 `zbs_sample`에 견본 구역(안개 해안, 늦가을 도심, 구도심 남역)을 짓고 이동한다. 기존 월드는 건드리지 않는다.
   이전 버전을 쓰던 서버는 `plugins/ZBS/zones.yml`을 지우고 다시 시작해야 새 구역의 전리품 등급이 적용된다.
3. `/zbs give pistol`, `/zbs give ammo_9mm 60`

| 조작 | 동작 |
|---|---|
| 좌클릭 | 사격. 기관단총·돌격소총은 누르고 있으면 연사 |
| 우클릭 | 조준. 탄 퍼짐과 반동이 줄고 시야가 좁아진다. 상자·문·시체는 그대로 연다 |
| F | 재장전 |

모드 없이 접속하면 우클릭 사격, 웅크리기 조준으로 동작한다.

| 명령 | 동작 |
|---|---|
| `/zbs give <이름> [수량]` | 총·탄약·음식·근접 무기 |
| `/zbs spawn <walker\|runner\|screamer> [수]` | 앞쪽에 좀비 스폰 |
| `/zbs noise <이름>` | 그 자리에서 소음 발생 |
| `/zbs loot <zone\|tier1\|tier2\|tier3\|off>` | 바라보는 상자를 전리품 상자로 지정·해제 |
| `/zbs stats` | 좀비 수와 틱당 처리 시간 |
| `/zbs reload` | 설정 다시 읽기. 오류가 있으면 이전 값을 유지하고 위치를 알려준다 |

## 구조

- `core/` — Paper에 의존하지 않는 규칙: 소음, 탄도, 방아쇠·재장전·반동, 좀비 판단, 확률표, 구역. 단위 테스트 대상.
- `client/` — Fabric 모드. 입력, 반동, 조준 자세만 맡고 명중과 탄약은 서버가 정한다. `core/`의 반동 규칙과 통신 형식을 같은 소스로 쓴다.
- `launcher/` — 윈도우용 설치 겸 실행기. 담긴 인스턴스나 Prism 버전을 바꾸면 `ZBS.csproj`의 `Version`을 올려야 이미 깐 사람도 다시 설치된다.
- `modpack/` — 런처가 받아 가는 파일. `tools/build_modpack.py`가 생성한다.
- `plugin/` — Paper 연동. 모든 수치는 `src/main/resources/*.yml`에 있다.
- `resourcepack/` — 총기·아이템 모델. `tools/build_models.py`가 생성하므로 JSON을 직접 고치지 않는다. `tools/preview_models.py`로 게임 없이 확인한다.

Phase 2 이후의 연결점:

- 구역별 안개·하늘·잎 색은 `plugin/src/main/resources/datapack`의 바이옴 파일이다. 시작할 때 등록되고 클라이언트로 전달된다.
- 발전기처럼 소리를 내는 것은 `NoiseBus.publish`만 부르면 좀비와 HUD가 반응한다.
- 7,000×7,000 티어 지도는 `ZoneResolver`를 새로 구현해 `ZbsPlugin.apply`에서 바꾼다.
- 전리품 표시는 상자 블록 자체에 저장되므로 구조물 템플릿을 복사하면 함께 따라간다.
