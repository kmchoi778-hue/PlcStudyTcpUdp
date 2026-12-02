# PLC STUDY TCP/UDP 테스트 툴 (안드로이드)

PLC·HMI·로봇 등 이더넷 장비와의 TCP/UDP 통신을 점검하는 교육·실습용 앱입니다.
© 2026 PLC STUDY · youtube.com/@plcstudy

## 기능
- **TCP 클라이언트**: 서버 IP/포트로 접속해 송수신
- **TCP 서버**: 최대 5대(설정에서 1~20대) 동시 접속, 클라이언트별 송신 대상 선택
- **UDP**: 로컬 포트 수신 + 상대 IP/포트 송신, 브로드캐스트 가능
- **TCP 서버 + UDP**: 두 프로토콜 동시 테스트, 송신 대상 TCP/UDP 전환
- **PING**: 횟수·패킷 크기 지정, 응답/평균/손실 표시
- **네트워크 정보**: IP, 서브넷 마스크, 게이트웨이, DNS, SSID, 신호 세기 (누르면 복사)
- **송신 옵션**: HEX 모드, 종단문자(없음/CR/LF/CR+LF), 문자코드(UTF-8/EUC-KR/ASCII),
  `<CR>` `<LF>` `<STX>` `<ETX>` 같은 제어문자 입력, 반복 송신(ms), 빠른 전송 버튼 4개
- **로그**: TX/RX 색상 구분, 시간·날짜·상대 IP 표시, 송수신 바이트 카운터,
  길게 눌러 복사, .txt 저장, 공유

## APK 빌드 (GitHub Actions)
PC에 안드로이드 개발 환경이 없어도 됩니다.

1. GitHub에서 새 저장소를 만듭니다. (예: `PlcStudyTcpUdp`)
2. 이 폴더의 **모든 파일**을 저장소에 올립니다.
   `.github` 폴더와 `gradlew`, `app/plcstudy.keystore`도 꼭 포함해야 합니다.
3. 저장소의 **Actions** 탭에서 `Build APK`가 자동으로 실행됩니다. 약 3~5분 걸립니다.
4. 완료된 실행을 누르고, 아래 **Artifacts**에서 `PLCSTUDY_TcpUdp_APK`를 내려받습니다.
5. 압축을 풀면 `PLCSTUDY_TcpUdp_YYMMDD_HHMM_v1.0.apk`가 있습니다. 폰에 옮겨 설치합니다.

같은 서명키(`app/plcstudy.keystore`)로 서명하므로, 새로 빌드한 APK도 기존 앱 위에 업데이트 설치됩니다.

Android Studio가 있다면 폴더를 열고 **Build > Build APK(s)** 로도 빌드할 수 있습니다.

## 사용 팁
- 폰과 PLC가 같은 Wi-Fi(같은 대역)에 있어야 합니다.
- PLC 이더넷 모듈을 **클라이언트(능동 오픈)** 로 설정했다면 앱은 **TCP 서버**,
  **서버(수동 오픈)** 로 설정했다면 앱은 **TCP 클라이언트**를 사용합니다.
- 빠른 전송 버튼: 탭하면 바로 송신, 길게 누르면 편집합니다.
- SSID가 안 보이면 앱의 위치 권한을 허용하고 폰의 위치를 켜세요.

## 아이콘 교체
`app/src/main/res/` 아래 `mipmap-*` 폴더의 `ic_launcher*.png`와
`drawable-nodpi/logo_plcstudy.png`를 바꾸면 아이콘과 로고가 바뀝니다.
