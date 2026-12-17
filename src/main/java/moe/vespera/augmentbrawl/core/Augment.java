package moe.vespera.augmentbrawl.core;

import java.util.*;

/** Stable identity, Korean card copy and the numeric keys used by the engine. */
public enum Augment {
    S01("한 겹 더", Kind.STAT, "hp=14", "최대 체력이 {hp} 늘어난다."),
    S02(
            "돌 주먹",
            Kind.ACTION,
            "attack=2 cd=1",
            "검 공격력 +{attack}. 완충 검으로 금 간 돌담을 때리면 한 칸을 부순다. 파괴 대기 {cd}초."),
    S03("손풀기", Kind.STAT, "haste=15", "검 공격 충전 속도가 {haste}% 빨라진다."),
    S04("가벼운 발", Kind.STAT, "speed=9", "지상 이동 속도가 {speed}% 빨라진다."),
    S05("행운의 조각", Kind.STAT, "crit=20", "검과 화살의 치명타 확률이 {crit}%p 오른다."),
    S06(
            "두꺼운 밑창",
            Kind.ACTION,
            "resist=20 brace=70 charge=0.25 cd=5",
            "적의 밀치기를 {resist}% 줄인다. 땅에서 {charge}초 멈추면 다음 한 번은 {brace}% 줄인다. 버티기 대기 {cd}초."),
    S07("깃털 갑옷", Kind.STAT, "reduction=20", "모든 투사체로 받는 피해가 {reduction}% 줄어든다."),
    S08("빠른 숨고르기", Kind.STAT, "wait=3", "비전투 기본 회복이 5초 대신 {wait}초 후 시작된다."),
    S09(
            "작은 송곳니",
            Kind.STAT,
            "steal=6",
            "흡혈 · 적의 체력을 실제로 깎은 양의 {steal}%를 회복한다. 화살, 소환수, 추가 피해, 지속 피해도 포함한다."),
    S10("두 번째 발판", Kind.ACTION, "jumps=1", "착지 전 공중에서 {jumps}회 더 점프할 수 있다."),
    S11(
            "도움닫기",
            Kind.ACTION,
            "sprint=5 boost=2",
            "땅에서 {sprint}블록 이상 연속 질주한 뒤 점프하면 수평으로 {boost}블록 더 나아간다."),
    S12(
            "조용한 조준",
            Kind.ACTION,
            "range=8 bonus=20",
            "웅크린 채 쏜 화살은 {range}블록 이상 날아가면 피해가 {bonus}% 늘어난다."),
    S13(
            "마중물",
            Kind.ACTION,
            "window=3 heal=6",
            "눈덩이 원본이나 파편으로 맞힌 적마다 한 발당 검 표식 하나를 남긴다. {window}초 안에 그 적을 검으로 치면 표식을 소모해 체력을 {heal}"
                    + " 회복한다."),
    S14(
            "큰 걸음",
            Kind.ACTION,
            "time=1.5 boost=3 cd=5",
            "한 칸 턱을 자동으로 오른다. 턱을 오른 뒤 {time}초 안에 지상 점프하면 앞으로 {boost}블록 더 뛴다. 도움닫기와 함께 쓰면 강한 도약 한 번만"
                    + " 적용한다. 대기 {cd}초."),
    S15(
            "올려치기",
            Kind.ACTION,
            "lift=1.6 cd=5",
            "지상에서 점프해 올라가는 동안 검을 맞히면 적 한 명을 약 {lift}블록 띄운다. 점프당 한 번, 같은 대상은 {cd}초간 다시 뜨지 않는다."),
    S16(
            "발구르기",
            Kind.ACTION,
            "fall=2 radius=2 push=1.5 cd=5",
            "{fall}블록 이상 내려와 착지하면 주변 {radius}블록의 적을 {push}블록 밀어낸다. 쿨타임 {cd}초."),
    S17(
            "바통 터치",
            Kind.ACTION,
            "window=4 damage=3",
            "검과 활을 번갈아 {window}초 안에 적중시키면 두 번째 공격의 피해가 {damage} 늘어난다."),
    S18(
            "첫눈",
            Kind.PASSIVE,
            "wait=5 time=1.5 slow=20",
            "전투를 {wait}초간 벗어나면 다음 검 또는 화살 적중 시 적을 {time}초간 {slow}% 둔화시킨다."),
    S19(
            "비상식량",
            Kind.PASSIVE,
            "threshold=35 time=3 heal=12 cd=18",
            "체력이 {threshold}% 이하로 떨어지면 {time}초에 걸쳐 체력을 {heal} 회복한다. 쿨타임 {cd}초."),
    S20(
            "세 번째 종",
            Kind.PASSIVE,
            "window=5 hits=3 damage=7",
            "같은 적에게 {window}초 안에 검이나 화살을 합쳐 {hits}회 맞히면 세 번째에 추가 피해 {damage}을 주고 해당 적의 횟수만 초기화한다. 한"
                    + " 번에 발사한 여러 화살은 적마다 1회만 센다."),
    S21(
            "잔돈 저금통",
            Kind.PASSIVE,
            "shield=4 ratio=50 cap=10 time=5",
            "비전투 기본 회복이 시작될 때 보호막 {shield}를 한 번 얻는다. 증강으로 발생한 초과 회복량의 {ratio}%를 보호막으로 전환한다. 이 증강의"
                    + " 보호막은 최대 {cap}이며 마지막 획득 후 {time}초간 유지된다."),
    S22(
            "토끼 굴",
            Kind.PASSIVE,
            "time=1.5 speed=18 cd=7",
            "피해를 받으면 {time}초간 이동 속도가 {speed}% 오른다. 쿨타임 {cd}초."),
    S23("밥 한 숟갈", Kind.PASSIVE, "heal=9 cd=3", "처치나 어시스트를 기록하면 체력을 {heal} 회복한다. 쿨타임 {cd}초."),
    S24(
            "호두 껍질",
            Kind.PASSIVE,
            "time=4 shield=9 cd=12",
            "적에게 피해를 받으면 {time}초간 보호막 {shield}를 얻는다. 쿨타임 {cd}초."),
    S25(
            "등불 요정",
            Kind.PASSIVE,
            "radius=5 heal=4 time=4 cd=6",
            "피해를 주면 요정이 {time}초간 따라온다. 회복이 필요해지면 자신과 {radius}블록 안의 체력 비율이 가장 낮은 부상 아군 한 명을 각각"
                    + " {heal} 회복한다. 실제 회복 또는 보호막 전환 시 대기 {cd}초."),
    S26(
            "눈 주머니",
            Kind.MODIFIER,
            "capacity=3 interval=4",
            "눈덩이를 최대 {capacity}개까지 보유하며 {interval}초마다 한 개씩 충전한다."),
    S27("꼬리별", Kind.MODIFIER, "time=2", "화살에 맞은 적의 윤곽이 자신과 아군에게 {time}초간 보인다."),
    S28(
            "양털 외투",
            Kind.MODIFIER,
            "window=2 reduction=12",
            "같은 적에게 {window}초 안에 다시 맞으면 두 번째 피격부터 받는 피해가 {reduction}% 줄어든다. 공격자별로 마지막 피격 시점부터"
                    + " {window}초가 지나면 초기화된다. 감소율은 중첩되지 않는다."),
    S29(
            "찹쌀 눈덩이",
            Kind.MODIFIER,
            "radius=2 time=2 slow=20",
            "눈덩이가 지면에 맞으면 반경 {radius}블록에 {time}초간 적을 {slow}% 둔화시키는 눈밭이 남는다."),
    S30(
            "옆걸음",
            Kind.ACTIVE,
            "distance=3 cd=9",
            "지상과 공중에서 이동 방향으로 최대 {distance}블록 피한다. 멈춰 있으면 뒤로 이동한다. 무적 시간은 없으며 벽이 있으면 벽 앞까지 이동한다. 이동"
                    + " 거리가 0블록이어도 발동 시 항상 {cd}초 쿨타임이 시작된다."),
    G01("참나무 심장", Kind.STAT, "hp=26 penalty=4", "최대 체력이 {hp} 늘어나고 이동 속도가 {penalty}% 줄어든다."),
    G02("황금 박자", Kind.STAT, "haste=30", "검 공격 충전 속도가 {haste}% 빨라진다."),
    G03(
            "정곡",
            Kind.STAT,
            "crit=30 critBonus=0.35",
            "검과 화살의 치명타 확률이 {crit}%p 오르고 치명타 피해 배율이 {critBonus} 늘어난다."),
    G04("따뜻한 손", Kind.STAT, "bonus=25", "자신이 발생시키는 회복량이 {bonus}% 늘어난다. 자신의 비전투 회복에도 적용된다."),
    G05(
            "반 블록의 차이",
            Kind.STAT,
            "reach=0.5 attackPenalty=10",
            "검 사거리가 {reach}블록 늘어나고 검 공격 속도가 {attackPenalty}% 감소한다. 한 칸 너머와 함께 쓰면 남은 공격 속도에서 한 번 더"
                    + " 줄어든다."),
    G06(
            "솜털 망토",
            Kind.STAT,
            "reduction=18 control=25",
            "공중에서 받는 피해가 {reduction}% 줄고 공중에서 방향을 바꿀 때 가속도가 {control}% 증가한다."),
    G07("묵직한 한 방", Kind.STAT, "bonus=50", "검 공격으로 적을 밀어내는 거리가 {bonus}% 늘어난다."),
    G08("구름 계단", Kind.ACTION, "jumps=2", "착지 전 공중에서 {jumps}회 더 점프할 수 있다."),
    G09(
            "착지 배달",
            Kind.ACTION,
            "fall=2 radius=6 damage=9 time=4 cd=6",
            "{fall}블록 이상 내려와 착지하면 작은 슬라임 한 마리가 나타나 {radius}블록 안의 가장 가까운 적에게 한 번 뛰어들어 피해를 {damage}"
                    + " 주고 사라진다. 수명 {time}초, 쿨타임 {cd}초."),
    G10(
            "민병대",
            Kind.PASSIVE,
            "wait=3 speed=30",
            "라운드 시작, 부활 또는 마지막 체력 피해로부터 {wait}초가 지나면 이동 속도가 {speed}% 오른다. 체력이 깎이면 즉시 해제된다. 공격하거나"
                    + " 보호막만 깎이면 유지된다."),
    G11(
            "낮은 자세",
            Kind.ACTION,
            "charge=1 window=2 damage=7 time=1 slow=30 cd=6",
            "{charge}초간 웅크렸다가 {window}초 안에 검을 맞히면 추가 피해 {damage}과 {time}초간 {slow}% 둔화를 준다. 쿨타임"
                    + " {cd}초."),
    G12(
            "공중 저격",
            Kind.ACTION,
            "damage=5 lift=1 cd=4",
            "공중에서 쏜 화살이 명중하면 피해가 {damage} 늘고 자신이 {lift}블록 떠오른다. 동시에 여러 화살을 발사해도 상승은 한 번만 발동한다. 쿨타임"
                    + " {cd}초."),
    G13(
            "검 끝의 종소리",
            Kind.ACTION,
            "radius=4 time=3 shield=6 hits=3 cd=6",
            "완전히 충전한 검 공격이 적중하면 자신과 반경 {radius}블록 내 아군에게 {time}초간 보호막 {shield}을 준다. 공격 쿨타임이 제거된"
                    + " 상태에서는 검 공격 {hits}회 적중 시 발동한다. 두 경우 모두 쿨타임은 {cd}초다."),
    G14(
            "좁은 틈",
            Kind.ACTION,
            "time=1 reduction=40 cd=7",
            "두 발이 지면에 닿은 상태에서 질주를 멈추고 웅크리면 {time}초간 받는 피해가 {reduction}% 줄어든다. 쿨타임 {cd}초."),
    G15(
            "되돌아온 겨울",
            Kind.ACTION,
            "window=3 damage=6 refund=1",
            "눈덩이 원본이나 파편으로 맞힌 적마다 한 발당 활 표식 하나를 남긴다. {window}초 안에 그 적에게 화살을 맞히면 활 표식을 소모해 피해를"
                + " {damage} 더 주고 눈덩이 {refund}개를 보유 한도까지 돌려받는다. 초과분은 사라지며 반환 후에도 빈칸이 남으면 충전 진행 시간을"
                + " 유지한다. S13의 검 표식과 독립적으로 관리한다."),
    G16(
            "나이테",
            Kind.PASSIVE,
            "hp=1 first=3",
            "정규 라운드마다 첫 처치 또는 도움으로 최대 체력 +{first}. 이후 기여마다 +{hp}. 경기 종료까지 제한 없이 쌓인다."),
    G17(
            "낙뢰 예보",
            Kind.PASSIVE,
            "window=4 threshold=30 delay=0.7 radius=2 damage=10 cd=8",
            "같은 적에게 {window}초 안에 누적 피해 {threshold}을 주면 그 적의 현재 위치에 경고 파티클을 표시한다. {delay}초 뒤 표시한 지점에"
                    + " 번개가 떨어져 반경 {radius}블록 내 적에게 피해를 {damage} 준다. 쿨타임 {cd}초."),
    G18(
            "마지막 단추",
            Kind.PASSIVE,
            "threshold=40 time=4 shield=16 cd=16",
            "보호막이 없을 때 피해를 받아 체력이 {threshold}% 이하가 되면 {time}초간 보호막 {shield}을 얻는다. 쿨타임 {cd}초."),
    G19(
            "벌집",
            Kind.PASSIVE,
            "damage=6 time=3 delay=0.35 cd=5",
            "피격 시 벌이 {delay}초간 경고한 뒤 공격자를 쫓아가 {damage}의 피해를 준다. 가까이 온 벌을 향해 검을 휘두르면 쫓아낼 수 있다. 수명"
                    + " {time}초, 대기 {cd}초."),
    G20(
            "추격의 북소리",
            Kind.PASSIVE,
            "radius=6 time=3 speed=25 cd=8",
            "적의 체력을 절반 아래로 떨어뜨리면 자신과 반경 {radius}블록 내 아군의 이동 속도가 {time}초간 {speed}% 오른다. 쿨타임 {cd}초."),
    G21(
            "달빛 우물",
            Kind.PASSIVE,
            "threshold=40 radius=3 time=3 heal=4 cd=8",
            "적에게 준 누적 피해가 {threshold}에 도달할 때마다 자신의 발밑에 반경 {radius}블록의 우물이 {time}초간 생긴다. 자신과 아군은 안에서"
                    + " 초당 체력을 {heal} 회복한다. 쿨타임 {cd}초."),
    G22(
            "유리 종",
            Kind.PASSIVE,
            "threshold=12 radius=3 damage=6 time=2 slow=25 cd=9",
            "감소 전 한 번의 피해가 {threshold} 이상이면 반경 {radius}블록 내 적에게 {damage}의 피해를 주고 {time}초간 {slow}%"
                    + " 둔화시킨다. 같은 탄의 동시 직격과 폭발은 합친다. 대기 {cd}초."),
    G23(
            "추가 배당",
            Kind.PASSIVE,
            "critBonus=0.4",
            "검과 화살을 합쳐 네 번째 적중마다 확정 치명타가 발생한다. 원래 치명타로 판정된 공격이면 치명타 피해 배율이 {critBonus} 더 오른다."),
    G24(
            "물수제비",
            Kind.PASSIVE,
            "radius=5 ratio=60 damage=6",
            "화살이 두 번째로 적중할 때마다 피격 지점에서 {radius}블록 안의 다른 적 한 명에게 피해의 {ratio}%가 튄다. 다른 적이 없으면 첫 대상에게"
                    + " 피해를 {damage} 더 준다. 튕긴 화살은 다시 튕기지 않는다. 다중 화살은 한 번 발사해 적중하면 1회만 센다."),
    G25(
            "눈사람의 팔",
            Kind.MODIFIER,
            "damage=5 time=2 radius=2 slow=30",
            "눈덩이 또는 그 파편이 적에게 맞으면 추가 피해 {damage}를 주고 그 자리에 {time}초간 반경 {radius}블록의 눈보라를 만든다. 안의 적은"
                    + " {slow}% 느려진다. 원본과 파편을 합쳐 한 발당 적 한 명에게 한 번만 발동한다."),
    G26(
            "조개 방패",
            Kind.MODIFIER,
            "time=1 reduction=60 cd=6 window=0.3 interval=1",
            "정면 피격부터 {time}초간 정면 피해를 {reduction}% 줄인다. 준비 중 검을 휘두른 직후 {window}초 안에 정면으로 온 일반 화살 한"
                    + " 발은 조준한 방향으로 되친다. 폭죽·귀환·화살비 제외. 시도 간격 {interval}초, 공통 대기 {cd}초."),
    G27(
            "바람 깃",
            Kind.MODIFIER,
            "speed=30 ratio=60",
            "화살이 {speed}% 빠르게 날아가고 첫 적을 관통해 뒤쪽 적 한 명에게 피해의 {ratio}%를 준다. G24와 함께 보유하면 조건 충족 시 관통과"
                    + " 튕김이 모두 발생한다. 추가 투사체가 서로 무한히 생성되지 않도록 한다."),
    G28(
            "벌꿀 장화",
            Kind.MODIFIER,
            "time=3 duration=1 slow=25 heal=5 cd=5",
            "질주하면 {time}초간 꿀 블록이 남는다. 적은 꿀에 달라붙고 {duration}초간 {slow}% 느려진다. 자신과 아군에게는 자유롭게 밟고 점프할 수"
                    + " 있는 벌집 블록으로 보이며 체력을 {heal} 회복한다. 대상별 쿨타임 {cd}초."),
    G29(
            "진주 도약",
            Kind.ACTIVE,
            "range=10 cd=14",
            "재사용 가능한 엔더 진주를 던져 {range}블록 안의 안전한 착탄 지점으로 피해 없이 순간이동한다. 전장 경계 밖이거나 이동할 수 없는 위치라면 발동을"
                    + " 취소하고 쿨타임을 소모하지 않는다. 쿨타임 {cd}초."),
    G30(
            "얼음 칸막이",
            Kind.ACTIVE,
            "range=7 time=3 cd=16",
            "{range}블록 안의 지정한 지면에 폭 3블록, 높이 2블록의 얼음벽을 {time}초간 세운다. 벽은 파괴할 수 없고 투사체와 아군·적의 통과를 막는다."
                    + " 기존 지형을 덮어쓰지 않는다. 쿨타임 {cd}초."),
    P01(
            "거인의 심장",
            Kind.STAT,
            "hp=45 attack=2 penalty=8",
            "최대 체력이 {hp} 늘고 검 공격력이 {attack} 오른다. 몸이 무거워져 이동 속도가 {penalty}% 줄어든다."),
    P02("유리 왕관", Kind.STAT, "bonus=32 taken=15", "주는 피해가 {bonus}% 늘고 받는 피해도 {taken}% 늘어난다."),
    P03(
            "붉은 주사위",
            Kind.STAT,
            "crit=50 critBonus=0.25",
            "검과 화살의 치명타 확률이 {crit}%p 오르고 치명타 피해 배율이 {critBonus} 늘어난다."),
    P04("바람의 주인", Kind.STAT, "speed=18", "이동 속도가 {speed}% 오르고 자신에게 걸리는 둔화 지속 시간이 절반으로 줄어든다."),
    P05(
            "한 칸 너머",
            Kind.STAT,
            "reach=1 distance=3 bonus=15 attackPenalty=20",
            "검 사거리가 {reach}블록 늘어나고 검 공격 속도가 {attackPenalty}% 감소한다. {distance}블록보다 먼 적을 검으로 치면 피해가"
                    + " {bonus}% 늘어난다."),
    P06(
            "푸른 맥박",
            Kind.STAT,
            "steal=10 regen=1",
            "흡혈 · 적의 체력을 실제로 깎은 양의 {steal}%를 회복한다. 전투 중에도 매초 최대 체력의 {regen}%를 추가로 회복한다."),
    P07("하늘 사다리", Kind.ACTION, "jumps=3", "착지 전 공중에서 {jumps}회 더 점프할 수 있다."),
    P08(
            "유성 착륙",
            Kind.ACTION,
            "fall=2 radius=4 damage=3 cap=30 cd=6",
            "{fall}블록 이상 내려와 착지하면 반경 {radius}블록 안의 적에게 내려온 높이 1블록당 피해를 {damage}씩 준다. 최대 피해 {cap},"
                    + " 쿨타임 {cd}초."),
    P09(
            "잔상 질주",
            Kind.ACTION,
            "sprint=8 window=3 delay=0.4 ratio=65 range=5 cd=5",
            "지상에서 {sprint}블록 질주한 뒤 {window}초 안에 검을 맞히면 {delay}초 후 피격 지점에서 잔상이 공격 방향으로 {range}블록까지"
                    + " 벤다. 벽 앞에서 멈추고 첫 적에게 원래 피해의 {ratio}%를 준다. 대기 {cd}초."),
    P10(
            "골목의 왕",
            Kind.ACTION,
            "window=0.45 damage=8 time=0.5 cd=6",
            "검으로 밀어낸 적이 {window}초 안에 벽에 부딪히면 추가 피해 {damage}, {time}초 속박. 얼음벽 포함, 한 칸 턱과 월드보더 제외."
                    + " 대상별 대기 {cd}초."),
    P11(
            "되감는 활시위",
            Kind.ACTION,
            "range=20 ratio=55 delay=0.2",
            "완충 화살은 적중하거나 {range}블록을 가면 돌아온다. 적중 시 관통을 마친 뒤 {delay}초 멈춘다. 귀환 중 같은 적을 한 번 더 맞혀 원래"
                    + " 피해의 {ratio}%를 준다."),
    P12(
            "숨은 샘",
            Kind.ACTION,
            "charge=1 time=4 radius=4 heal=6 cd=14",
            "제자리에서 {charge}초 웅크린 뒤 그 자리에서 일어나면 {time}초간 반경 {radius}블록 내 자신과 아군을 초당 {heal} 회복한다. 웅크린"
                    + " 채 움직이면 취소. 설치 후 대기 {cd}초."),
    P13(
            "눈길 개척자",
            Kind.ACTION,
            "time=4 speed=35 slow=25 cd=7",
            "눈덩이가 지나간 아래의 바닥이 {time}초간 미끄러운 얼음으로 변한 뒤 원래대로 돌아온다. 얼음길에서 자신과 아군은 {speed}% 빨라지고 적은"
                    + " {slow}% 느려진다. 쿨타임 {cd}초."),
    P14(
            "불사조",
            Kind.PASSIVE,
            "hp=40 time=1",
            "치명적인 피해를 받으면 최대 체력의 {hp}%로 부활하고 {time}초간 무적이 된다. 정규 라운드마다 1회, 연장전에서도 별도로 1회 발동한다. 발동 시"
                    + " 사망을 막는다. 처치·어시스트를 기록하거나 점수를 지급하지 않으며, 해당 보상 증강도 발동하지 않는다."),
    P15(
            "번개 고리",
            Kind.PASSIVE,
            "window=3 damage=8 radius=5 cd=5",
            "같은 적에게 {window}초 안에 체력 피해를 두 번 주면 번개가 친다. {radius}블록 안의 다른 적 둘까지 이어지며 각각 피해 {damage}."
                    + " 같은 탄의 동시 직격과 폭발은 한 번으로 센다. 대기 {cd}초."),
    P16(
            "눈사람 공방",
            Kind.PASSIVE,
            "threshold=35 time=6 interval=1 radius=8 damage=4 cd=12",
            "적에게 누적 피해 {threshold}를 주면 {time}초간 눈사람을 소환한다. 눈사람은 {interval}초마다 {radius}블록 안의 가장 가까운"
                    + " 적에게 피해 {damage}의 눈덩이를 던진다. 주인의 눈덩이 증강을 계승하지만 눈사람의 공격으로 새 눈사람을 소환할 수 없다. 쿨타임"
                    + " {cd}초."),
    P17(
            "금이 간 종",
            Kind.PASSIVE,
            "radius=3 damage=12 time=5 shield=10 cd=10",
            "피해로 보호막이 깨지면 반경 {radius}블록 내 적에게 피해 {damage}를 준다. 다른 증강으로 얻은 보호막도 인정하며 시간 만료는 제외한다."
                    + " 보호막 없이 교전에 진입하면 {time}초간 보호막 {shield}을 얻는다. 두 효과의 쿨타임은 각각 {cd}초다."),
    P18(
            "홍수 경보",
            Kind.PASSIVE,
            "heal=2 threshold=20 radius=4 damage=10 cd=5",
            "검 적중 시 체력 {heal} 회복. 실제 회복이 {threshold} 쌓이면 다음 검 적중 때 반경 {radius}블록 내 적에게 {damage}의"
                    + " 피해를 준다. 자연 회복·아군 치유 포함. 파동 대기 {cd}초."),
    P19(
            "가시 정원",
            Kind.PASSIVE,
            "threshold=25 time=3 radius=3 damage=5 slow=20 cd=9",
            "적에게 받은 누적 피해가 {threshold}에 도달하면 발밑에 {time}초간 반경 {radius}블록의 가시밭을 만든다. 적은 열매 덤불에 걸리며 초당"
                    + " 피해 {damage}를 받고 {slow}% 느려진다. 자신과 아군에게는 안전한 꽃밭으로 보인다. 쿨타임 {cd}초."),
    P20(
            "겨울잠",
            Kind.PASSIVE,
            "wait=3 heal=12 time=6 shield=12 cd=12",
            "피해를 주거나 받지 않고 {wait}초를 보내면 즉시 체력을 {heal} 회복하고 {time}초간 보호막 {shield}를 얻는다. 교전당 한 번, 쿨타임"
                    + " {cd}초."),
    P21(
            "깊은 광맥",
            Kind.PASSIVE,
            "hits=10 hp=2 attack=0.5",
            "검과 화살을 합쳐 {hits}회 적중할 때마다 최대 체력이 {hp}, 검과 화살의 피해가 {attack}씩 증가한다. 두 증가량 모두 상한이 없다."
                    + " 사망하거나 라운드가 바뀌어도 경기 종료까지 유지된다."),
    P22(
            "늑대의 약속",
            Kind.PASSIVE,
            "radius=6 threshold=40 time=5 reduction=30 heal=4 cd=16",
            "자신이나 {radius}블록 안의 아군이 피해를 받아 체력 {threshold}% 아래로 내려가면 늑대가 그 대상을 {time}초간 지킨다. 받는 피해가"
                    + " {reduction}% 줄고 초당 {heal}씩 회복한다. 쿨타임 {cd}초."),
    P23(
            "해 질 녘",
            Kind.PASSIVE,
            "time=3 radius=3 reduction=25 cd=7",
            "직접 공격 세 번마다 세 번째 적중 지점에 {time}초간 반경 {radius}블록의 황혼 지대가 생긴다. 피해가 발생할 때마다 적 플레이어가 지대 안에"
                + " 있으면 그 플레이어가 주는 모든 피해를 {reduction}% 줄인다. 검·화살·눈덩이·증강 추가 피해·지속 피해·소환수 피해에 적용하며"
                + " 소환수는 주인의 현재 위치를 기준으로 한다. 쿨타임 {cd}초."),
    P24(
            "태엽 풀린 검",
            Kind.MODIFIER,
            "ratio=45 interval=0.25",
            "검 공격이 충전 대기 없이 발동하고 완전 충전 피해의 {ratio}%를 준다. 같은 적에게는 기본 {interval}초마다 한 번 적중하며 사거리 증강을"
                    + " 얻으면 이 간격이 늘어난다. 공격 충전 속도 보너스는 절반만큼 검 피해에 더한다. 유효 적중에는 흡혈과 적중 효과가 적용된다."),
    P25(
            "부채꼴 활",
            Kind.MODIFIER,
            "center=80 side=45 cap=125",
            "화살 세 발을 부채꼴로 발사한다. 중앙 {center}%, 양옆 각각 {side}%로 한 적에게는 최대 {cap}%의 피해를 준다. 귀환 피해 상한은"
                    + " 별도로 계산한다. 적중 횟수는 발사당 적마다 한 번만 센다."),
    P26(
            "한겨울 축제",
            Kind.MODIFIER,
            "damage=7 time=1 slow=35",
            "눈덩이가 처음 충돌하면 세 조각으로 분열한다. 조각은 처음 맞힌 적에게 피해 {damage}과 {time}초간 {slow}% 둔화를 준다. 한 적은 최대"
                    + " 두 조각까지 맞고 파편은 다시 분열하지 않는다. P16 눈사람의 눈덩이에도 적용한다. 별도 쿨타임은 없다."),
    P27(
            "광부의 안전모",
            Kind.MODIFIER,
            "time=4 reduction=35 cap=15 duration=5 cd=15",
            "최초 피격부터 {time}초간 다른 방어 증강의 피해 감소보다 먼저 피해의 {reduction}%를 막는다. 종료 시 안전모가 막은 피해 합계의 절반을"
                    + " 최대 {cap}까지 {duration}초간 보호막으로 얻는다. 보호막이 깨지면 P17과 연계할 수 있다. 쿨타임 {cd}초."),
    P28(
            "메아리 갑옷",
            Kind.MODIFIER,
            "ratio=18 time=4 cap=18",
            "피해 감소 적용 후 보호막이 흡수한 양과 실제 체력 감소량을 합쳐 그 {ratio}%를 {time}초간 저장한다. 최대 저장량은 {cap}이다. 그 안에"
                    + " 검이나 화살을 적중시키면 저장량을 전부 소모해 그만큼 추가 피해를 준다. 별도 쿨타임은 없다."),
    P29(
            "어제의 나",
            Kind.ACTIVE,
            "heal=30 cd=22",
            "정규 라운드 시작, 연장전 시작, 일반 부활 후 첫 {lock}초간 사용할 수 없다. 현재 목숨과 라운드의 3초 전 위치로 돌아간다. 벽과 겹치면 가장"
                + " 가까운 빈 공간으로 옮긴다. 경계 밖이면 불타며 피해를 받고, 바닥이 없으면 그대로 떨어진다. 현재 체력이 당시보다 낮으면 차이만큼 최대"
                + " {heal}까지 복구한다. 증강 쿨타임은 되돌리지 않는다. 쿨타임 {cd}초."),
    P30(
            "작은 일식",
            Kind.ACTIVE,
            "range=8 radius=4 push=1 damage=5 cd=21",
            "{range}블록 안에 반경 {radius}블록의 소용돌이를 3초간 만든다. 매초 적을 중심으로 {push}블록 끌어당기고 피해 {damage}를 준다."
                    + " 아군은 제외한다. 쿨타임 {cd}초."),
    // Append new cards to keep the original 90 model and HUD indices stable.
    G31(
            "화살비",
            Kind.PASSIVE,
            "radius=3 arrows=15 damage=4 delay=0.45 interval=0.2 cd=6",
            "화살이 적이나 지형에 맞으면 {delay}초 뒤 반경 {radius}블록에 {arrows}발이 세 차례로 나뉘어 떨어진다. {interval}초 간격으로"
                    + " 범위 안의 적에게 매번 피해를 {damage}씩 준다. 지붕으로 피할 수 있다. 폭죽 전문가와 연계된다. 쿨타임 {cd}초."),
    G32(
            "마법 공학",
            Kind.ACTION,
            "range=12 ratio=60 cd=1.5",
            "검을 휘두르면 조준한 방향으로 {range}블록을 날아가는 검기를 발사한다. 처음 맞힌 적에게 검 공격력의 {ratio}%만큼 피해를 준다. 허공에서도"
                    + " 발동한다. 쿨타임 {cd}초."),
    P31(
            "기관총",
            Kind.MODIFIER,
            "cd=0.35 ratio=45",
            "활을 당기는 동안 {cd}초마다 최대 활 피해의 {ratio}%로 자동 발사한다. 손을 떼면 추가 발사 없이 멈춘다. 1초 이상 당긴 뒤 발사한 탄에는"
                    + " 되감는 활시위도 적용된다."),
    P32(
            "폭죽 전문가",
            Kind.MODIFIER,
            "direct=80 splash=35 radius=2.5 interval=1",
            "화살이 폭죽이 된다. 직격 {direct}%, 첫 충돌 시 반경 {radius}블록에 {splash}% 추가 피해. 화살비도 폭죽으로 변한다. 본체가 금"
                    + " 간 돌담을 직격하면 발사당 최대 한 칸을 부순다. 파괴 간격 {interval}초."),
    G33(
            "붉은 추격",
            Kind.PASSIVE,
            "hits=3 window=4 interval=0.4 time=3 damage=2 speed=20",
            "같은 적에게 {window}초 안에 검 {hits}회 적중 시 {time}초간 매초 피해 {damage}. 출혈 중인 적을 향해 달리면 이동 속도"
                    + " +{speed}%. 중첩 간격 {interval}초."),
    G34(
            "졸음깃",
            Kind.MODIFIER,
            "delay=0.7 time=1.2 duration=5 cd=12",
            "완충 화살이 맞으면 {delay}초 후 {time}초간 재운다. 잠든 적은 피해를 받으면 즉시 깨어난다. 대상은 깨어난 뒤 {duration}초간 수면"
                    + " 면역. 기관총은 1초 이상 당겨야 한다. 대기 {cd}초."),
    P33(
            "돌파 전선",
            Kind.ACTION,
            "range=14 sprint=3 radius=4 time=2 reduction=65 cd=9",
            "검을 들고 {range}블록 안의 적에게 {sprint}블록 질주하면 {time}초간 자신을 따라오는 방어 원이 생긴다. 반경 {radius}블록 밖에서"
                    + " 발사한 직사 화살과 검기의 피해가 {reduction}% 감소한다. 대기 {cd}초."),
    P34(
            "축소 엔진",
            Kind.MODIFIER,
            "scale=75",
            "몸과 피격 범위가 원래 크기의 {scale}%로 줄어든다. 눈높이도 낮아진다. 이동 속도는 유지한다."),
    P35(
            "연속 발도",
            Kind.ACTION,
            "distance=3 window=1.5 ratio=65 cd=7",
            "질주 검격을 맞힌 뒤 {window}초 안에 전진하며 허공에 검을 휘두르면 바라보는 방향으로 최대 {distance}블록 돌진한다. 벽에서 멈추고 첫"
                    + " 적에게 검 공격력의 {ratio}% 피해. 대기 {cd}초.");

    public enum Kind {
        STAT("능력치"),
        ACTION("기본 행동"),
        PASSIVE("자동 발동"),
        MODIFIER("규칙 변형"),
        ACTIVE("액티브");
        public final String label;

        Kind(String label) {
            this.label = label;
        }
    }

    public enum Grade {
        SILVER("실버", 0xBBD6E8),
        GOLD("골드", 0xFFCB59),
        PRISM("프리즘", 0xD6A4FF);
        public final String label;
        public final int rgb;

        Grade(String label, int rgb) {
            this.label = label;
            this.rgb = rgb;
        }
    }

    public final String title;
    public final Kind kind;
    public final Grade grade;
    public final Map<String, Double> defaults;
    final String template;

    Augment(String title, Kind kind, String params, String template) {
        this.title = title;
        this.kind = kind;
        this.grade =
                switch (name().charAt(0)) {
                    case 'S' -> Grade.SILVER;
                    case 'G' -> Grade.GOLD;
                    default -> Grade.PRISM;
                };
        this.template = template;
        var map = new LinkedHashMap<String, Double>();
        for (String pair : params.split(" ")) {
            String[] fields = pair.split("=");
            map.put(fields[0], Double.parseDouble(fields[1]));
        }
        defaults = Collections.unmodifiableMap(map);
    }

    public boolean active() {
        return kind == Kind.ACTIVE;
    }

    public static Optional<Augment> find(String value) {
        return Arrays.stream(values())
                .filter(
                        a ->
                                a.name().equalsIgnoreCase(value)
                                        || a.title.replace(" ", "").equals(value.replace(" ", "")))
                .findFirst();
    }
}
