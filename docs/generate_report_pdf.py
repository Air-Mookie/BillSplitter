# -*- coding: utf-8 -*-
"""
Bill-Splitter 캡스톤 발표 보고서 PDF 생성 스크립트
reportlab + 맑은고딕 한글 폰트 사용
"""

from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm, cm
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.colors import HexColor, white, black
from reportlab.lib.enums import TA_CENTER, TA_LEFT, TA_JUSTIFY, TA_RIGHT
from reportlab.platypus import (
    SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle,
    PageBreak, KeepTogether, HRFlowable
)
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus.flowables import Flowable
import os

# ── 한글 폰트 등록 ──
FONT_PATH = "C:/Windows/Fonts/malgun.ttf"
FONT_BOLD_PATH = "C:/Windows/Fonts/malgunbd.ttf"
pdfmetrics.registerFont(TTFont("Malgun", FONT_PATH))
pdfmetrics.registerFont(TTFont("MalgunBold", FONT_BOLD_PATH))

# ── 색상 정의 ──
PRIMARY = HexColor("#1A73E8")
DARK = HexColor("#1A1A2E")
ACCENT = HexColor("#E94560")
TEAL = HexColor("#00897B")
LIGHT_BG = HexColor("#F0F4FF")
LIGHT_GRAY = HexColor("#F5F5F5")
MID_GRAY = HexColor("#E0E0E0")
TEXT_GRAY = HexColor("#555555")

# ── 스타일 정의 ──
def make_styles():
    s = {}
    s['cover_title'] = ParagraphStyle('CoverTitle', fontName='MalgunBold', fontSize=28,
        textColor=white, alignment=TA_CENTER, leading=36, spaceAfter=8)
    s['cover_sub'] = ParagraphStyle('CoverSub', fontName='Malgun', fontSize=14,
        textColor=HexColor("#B0C4FF"), alignment=TA_CENTER, leading=20)
    s['cover_info'] = ParagraphStyle('CoverInfo', fontName='Malgun', fontSize=11,
        textColor=HexColor("#90A4DD"), alignment=TA_CENTER, leading=16)

    s['h1'] = ParagraphStyle('H1', fontName='MalgunBold', fontSize=20,
        textColor=PRIMARY, spaceBefore=20, spaceAfter=10, leading=26,
        borderPadding=(0, 0, 4, 0))
    s['h2'] = ParagraphStyle('H2', fontName='MalgunBold', fontSize=14,
        textColor=DARK, spaceBefore=14, spaceAfter=6, leading=20)
    s['h3'] = ParagraphStyle('H3', fontName='MalgunBold', fontSize=12,
        textColor=TEAL, spaceBefore=10, spaceAfter=4, leading=16)

    s['body'] = ParagraphStyle('Body', fontName='Malgun', fontSize=10,
        textColor=black, leading=16, spaceAfter=4, alignment=TA_JUSTIFY)
    s['body_sm'] = ParagraphStyle('BodySm', fontName='Malgun', fontSize=9,
        textColor=TEXT_GRAY, leading=14, spaceAfter=2)
    s['bullet'] = ParagraphStyle('Bullet', fontName='Malgun', fontSize=10,
        textColor=black, leading=16, spaceAfter=2, leftIndent=16,
        bulletIndent=4, bulletFontSize=10)
    s['code'] = ParagraphStyle('Code', fontName='Courier', fontSize=8.5,
        textColor=HexColor("#333333"), leading=12, spaceAfter=2,
        backColor=LIGHT_GRAY, borderPadding=4, leftIndent=8)
    s['code_kr'] = ParagraphStyle('CodeKR', fontName='Malgun', fontSize=8.5,
        textColor=HexColor("#333333"), leading=12, spaceAfter=2,
        backColor=LIGHT_GRAY, borderPadding=4, leftIndent=8)

    s['th'] = ParagraphStyle('TH', fontName='MalgunBold', fontSize=9,
        textColor=white, alignment=TA_CENTER, leading=13)
    s['td'] = ParagraphStyle('TD', fontName='Malgun', fontSize=9,
        textColor=black, leading=13)
    s['td_c'] = ParagraphStyle('TDC', fontName='Malgun', fontSize=9,
        textColor=black, alignment=TA_CENTER, leading=13)
    s['caption'] = ParagraphStyle('Caption', fontName='Malgun', fontSize=8,
        textColor=TEXT_GRAY, alignment=TA_CENTER, leading=12, spaceAfter=8)
    s['page_num'] = ParagraphStyle('PageNum', fontName='Malgun', fontSize=8,
        textColor=TEXT_GRAY, alignment=TA_CENTER)

    s['formula'] = ParagraphStyle('Formula', fontName='MalgunBold', fontSize=11,
        textColor=ACCENT, alignment=TA_CENTER, leading=18, spaceAfter=4,
        backColor=HexColor("#FFF0F3"), borderPadding=8)

    s['toc_item'] = ParagraphStyle('TOCItem', fontName='Malgun', fontSize=11,
        textColor=DARK, leading=22, leftIndent=8)
    return s

S = make_styles()

# ── 헬퍼 함수들 ──
def heading1(text):
    return Paragraph(text, S['h1'])

def heading2(text):
    return Paragraph(text, S['h2'])

def heading3(text):
    return Paragraph(text, S['h3'])

def body(text):
    return Paragraph(text, S['body'])

def body_sm(text):
    return Paragraph(text, S['body_sm'])

def bullet(text):
    return Paragraph(f"<bullet>&bull;</bullet> {text}", S['bullet'])

def code_line(text):
    # 한글이 포함된 코드 라인은 Malgun Gothic 폰트 사용 (Courier는 한글 미지원)
    import re
    if re.search(r'[\uac00-\ud7af\u3131-\u3163\u3200-\u321e]', text):
        return Paragraph(text, S['code_kr'])
    return Paragraph(text, S['code'])

def code_kr(text):
    return Paragraph(text, S['code_kr'])

def formula(text):
    return Paragraph(text, S['formula'])

def spacer(h=6):
    return Spacer(1, h)

def hr():
    return HRFlowable(width="100%", thickness=1, color=MID_GRAY, spaceBefore=6, spaceAfter=6)

def make_table(headers, rows, col_widths=None):
    """테이블 생성 헬퍼"""
    w = col_widths or [None] * len(headers)
    header_cells = [Paragraph(h, S['th']) for h in headers]
    data = [header_cells]
    for row in rows:
        data.append([Paragraph(str(c), S['td']) for c in row])
    t = Table(data, colWidths=col_widths, repeatRows=1)
    t.setStyle(TableStyle([
        ('BACKGROUND', (0, 0), (-1, 0), PRIMARY),
        ('TEXTCOLOR', (0, 0), (-1, 0), white),
        ('ALIGN', (0, 0), (-1, 0), 'CENTER'),
        ('FONTNAME', (0, 0), (-1, -1), 'Malgun'),
        ('FONTSIZE', (0, 0), (-1, -1), 9),
        ('BOTTOMPADDING', (0, 0), (-1, 0), 8),
        ('TOPPADDING', (0, 0), (-1, 0), 8),
        ('BOTTOMPADDING', (0, 1), (-1, -1), 5),
        ('TOPPADDING', (0, 1), (-1, -1), 5),
        ('ROWBACKGROUNDS', (0, 1), (-1, -1), [white, LIGHT_GRAY]),
        ('GRID', (0, 0), (-1, -1), 0.5, MID_GRAY),
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
    ]))
    return t


def draw_cover_page(canvas, doc):
    """표지를 onFirstPage 콜백으로 그림 (Flowable 크기 제한 회피)"""
    c = canvas
    w, h = A4

    # 배경 그라데이션 효과 (단색 블록으로 근사)
    c.setFillColor(HexColor("#0D1B3E"))
    c.rect(0, 0, w, h, fill=1, stroke=0)
    c.setFillColor(HexColor("#152A5E"))
    c.rect(0, h * 0.3, w, h * 0.7, fill=1, stroke=0)
    c.setFillColor(PRIMARY)
    c.rect(0, h * 0.55, w, h * 0.45, fill=1, stroke=0)

    # 장식 라인
    c.setStrokeColor(HexColor("#4A90D9"))
    c.setLineWidth(2)
    c.line(w * 0.15, h * 0.48, w * 0.85, h * 0.48)

    # 타이틀
    c.setFont("MalgunBold", 32)
    c.setFillColor(white)
    c.drawCentredString(w / 2, h * 0.72, "Bill-Splitter")

    c.setFont("Malgun", 15)
    c.setFillColor(HexColor("#D0DFFF"))
    c.drawCentredString(w / 2, h * 0.65, "국내/해외 겸용 스마트 정산 앱")

    c.setFont("Malgun", 11)
    c.setFillColor(HexColor("#A0BAEE"))
    c.drawCentredString(w / 2, h * 0.59,
        "OCR 영수증 인식 → 스마트 정산 → AI 자동 분류 가계부")

    # 하단 정보
    c.setFont("MalgunBold", 13)
    c.setFillColor(white)
    c.drawCentredString(w / 2, h * 0.28, "캡스톤 디자인 프로젝트 발표 보고서")

    c.setFont("Malgun", 11)
    c.setFillColor(HexColor("#90A4DD"))
    c.drawCentredString(w / 2, h * 0.22, "개발자: 현수")
    c.drawCentredString(w / 2, h * 0.18, "2026년 3월")

    c.setFont("Malgun", 9)
    c.setFillColor(HexColor("#7088BB"))
    c.drawCentredString(w / 2, h * 0.10,
        "Kotlin · Jetpack Compose · ML Kit OCR · CameraX · Room · Hilt · Retrofit")


# ══════════════════════════════════════════════════════════════
# PDF 본문 구성
# ══════════════════════════════════════════════════════════════

def build_pdf():
    output_path = os.path.join(os.path.dirname(__file__), "BillSplitter_발표보고서.pdf")

    doc = SimpleDocTemplate(
        output_path,
        pagesize=A4,
        leftMargin=2.2 * cm, rightMargin=2.2 * cm,
        topMargin=2 * cm, bottomMargin=2 * cm
    )

    pw = A4[0] - 4.4 * cm  # 사용 가능 폭
    story = []

    # ══════════════════════════════
    # 표지 — onFirstPage 콜백으로 그림 (아래 doc.build에서 처리)
    # ══════════════════════════════
    story.append(PageBreak())

    # ══════════════════════════════
    # 목차
    # ══════════════════════════════
    story.append(heading1("목차"))
    story.append(hr())
    toc_items = [
        "1. 프로젝트 개요",
        "2. 문제 정의 — 왜 N빵이 아닌가?",
        "3. 핵심 기능 설계",
        "4. 시스템 아키텍처",
        "5. 기술 스택 및 선택 근거",
        "6. 핵심 알고리즘 — 가중 분배 공식",
        "7. 뼈대 코드 (핵심 발췌)",
        "8. 영수증 OCR 가계부 (자동 분류 + 시각화)",
        "9. 차별화 분석 — 기존 앱과 비교",
        "10. 에러 핸들링 & 엣지 케이스",
        "11. 테스트 전략",
        "12. 화면 흐름 & UI 설계",
        "13. 14주 개발 로드맵",
        "14. 완성도 평가 & 향후 발전 방향",
    ]
    for item in toc_items:
        story.append(Paragraph(item, S['toc_item']))
    story.append(PageBreak())

    # ══════════════════════════════
    # 1. 프로젝트 개요
    # ══════════════════════════════
    story.append(heading1("1. 프로젝트 개요"))
    story.append(hr())
    story.append(body(
        "<b>Bill-Splitter</b>는 영수증 사진 한 장으로 국내/해외 식사비를 "
        "<b>먹은 만큼 정확하게</b> 정산하는 Android 앱입니다."
    ))
    story.append(spacer(4))
    story.append(body(
        "기존 N빵(균등 분할)의 구조적 불공정을 해결하기 위해, "
        "OCR로 영수증을 자동 인식하고, 세금·팁·환율·카드수수료를 "
        "각자가 먹은 비율에 따라 <b>가중 분배(Weighted Split)</b>합니다."
    ))
    story.append(spacer(8))

    overview_data = [
        ["프로젝트명", "Bill-Splitter (국내/해외 겸용 스마트 정산 앱)"],
        ["개발 언어", "Kotlin"],
        ["UI 프레임워크", "Jetpack Compose (Material Design 3)"],
        ["아키텍처", "Clean Architecture + MVVM"],
        ["핵심 기술", "Google ML Kit OCR, CameraX, Room, Retrofit, Hilt"],
        ["타겟 플랫폼", "Android 8.0 (API 26) 이상"],
        ["패키지명", "com.hyeonsu.billsplitter"],
    ]
    t = Table(
        [[Paragraph(r[0], S['td']), Paragraph(r[1], S['td'])] for r in overview_data],
        colWidths=[pw * 0.3, pw * 0.7]
    )
    t.setStyle(TableStyle([
        ('FONTNAME', (0, 0), (-1, -1), 'Malgun'),
        ('FONTSIZE', (0, 0), (-1, -1), 9),
        ('BACKGROUND', (0, 0), (0, -1), LIGHT_BG),
        ('FONTNAME', (0, 0), (0, -1), 'MalgunBold'),
        ('GRID', (0, 0), (-1, -1), 0.5, MID_GRAY),
        ('TOPPADDING', (0, 0), (-1, -1), 6),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 6),
        ('LEFTPADDING', (0, 0), (-1, -1), 8),
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
    ]))
    story.append(t)
    story.append(PageBreak())

    # ══════════════════════════════
    # 2. 문제 정의
    # ══════════════════════════════
    story.append(heading1("2. 문제 정의 — 왜 N빵이 아닌가?"))
    story.append(hr())

    story.append(heading2("2-1. 메뉴 가격 편차와 음주 여부"))
    story.append(body(
        "4명이 식사했는데 한 명은 8,000원 파스타, 한 명은 45,000원 스테이크에 와인 2잔을 시켰다면, "
        "N빵 시 파스타를 먹은 사람이 <b>만 원 이상 더 내는 구조적 불공정</b>이 발생합니다."
    ))
    story.append(spacer())

    story.append(heading2("2-2. 해외의 세금·팁 구조"))
    story.append(body(
        "미국 영수증은 Subtotal → Tax(8~10%) → Tip(15~20%)이 단계적으로 붙습니다. "
        "많이 먹은 사람이 세금과 팁도 비례해서 더 내야 공정하지만, "
        "이걸 현장에서 <b>암산하는 것은 사실상 불가능</b>합니다."
    ))
    story.append(spacer())

    story.append(heading2("2-3. MZ세대 정확한 정산 트렌드"))
    story.append(body(
        "토스, 카카오페이 모두 '각자 계산' 기능을 도입한 것은 "
        "정에 기반한 N빵에서 <b>데이터 기반 정산</b>으로 문화가 변하고 있기 때문입니다. "
        "본 앱은 이 트렌드를 OCR 자동화로 한 단계 더 발전시킨 것입니다."
    ))
    story.append(spacer())

    story.append(heading2("2-4. 해외여행 특수성"))
    story.append(body(
        "해외여행 중 4~5명이 매끼 다른 메뉴를 시키면서 환율과 수수료까지 고려해 "
        "수기로 정산하면 여행 마지막 날 정산 분쟁이 발생하는 것이 현실입니다. "
        "<b>영수증 한 장 찍으면 끝나는 UX</b>가 이 문제를 해결합니다."
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 3. 핵심 기능 설계
    # ══════════════════════════════
    story.append(heading1("3. 핵심 기능 설계"))
    story.append(hr())

    story.append(heading2("3-1. 공통 기능"))
    story.append(make_table(
        ["기능", "설명"],
        [
            ["OCR 영수증 스캔", "Google ML Kit v2로 카메라 촬영 or 갤러리 이미지에서 메뉴명/가격 추출"],
            ["드래그 앤 드롭 메뉴 배분", "인식된 메뉴 블록을 참가자 프로필로 드래그하여 할당"],
            ["실시간 정산 대시보드", "각 참가자별 소계(Subtotal)가 실시간 업데이트"],
            ["공동 메뉴 분할", "같이 먹은 메뉴는 long-press → 인원 선택 → 자동 n등분"],
            ["정산 리포트 이미지 공유", "최종 결과를 카드 형태 이미지로 렌더링 → 카카오톡 공유"],
        ],
        col_widths=[pw * 0.3, pw * 0.7]
    ))
    story.append(spacer(8))

    story.append(heading2("3-2. 국내 모드 (KRW)"))
    story.append(make_table(
        ["기능", "설명"],
        [
            ["VAT 자동 감지", "영수증 하단 '부가세' 텍스트 파싱 → 포함/별도 판별"],
            ["할인/쿠폰 반영", "'할인 -3,000원' 감지 시 전체 할인을 비율 배분"],
            ["카카오페이 송금 딥링크", "정산 결과에서 버튼 하나로 카카오페이 송금 화면 이동"],
        ],
        col_widths=[pw * 0.3, pw * 0.7]
    ))
    story.append(spacer(8))

    story.append(heading2("3-3. 해외 모드 (USD / JPY / EUR)"))
    story.append(make_table(
        ["기능", "설명"],
        [
            ["Tip 계산기", "15% / 18% / 20% / 커스텀 — 각자 Subtotal 비율 기반 가중 분배"],
            ["Tax 가중 분배", "영수증의 세금 총액을 개인별 소계 비율로 정확히 나눔"],
            ["실시간 환율 변환", "ExchangeRate API → 외화 금액을 KRW로 자동 변환"],
            ["해외카드 수수료 반영", "Visa/Master 1.0% + 국제브랜드 0.2% 등 커스텀 수수료율 적용"],
            ["통화 자동 감지", "OCR에서 $, ¥, € 기호 감지 → 해당 통화 모드 자동 전환"],
        ],
        col_widths=[pw * 0.3, pw * 0.7]
    ))
    story.append(spacer(8))

    story.append(heading2("3-4. 추가 기능 (Tier 구분)"))
    story.append(make_table(
        ["Tier", "기능", "기술 포인트"],
        [
            ["Tier 1\n(필수)", "OCR 수동 보정 UI\n영수증 히스토리\n다크 모드", "EditText 오버레이 + 바운딩 박스\nRoom + Flow 리스트\nMaterial3 Dynamic Color"],
            ["Tier 2\n(A+)", "영수증 기울기 보정\n멀티 영수증 합산\n참가자 프리셋", "OpenCV getPerspectiveTransform\nSession 개념\nRoom Entity"],
            ["Tier 3\n(보너스)", "AI 메뉴-가격 매칭\n그룹 정산 링크 공유", "LLM API\nFirebase Dynamic Link"],
        ],
        col_widths=[pw * 0.15, pw * 0.4, pw * 0.45]
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 4. 시스템 아키텍처
    # ══════════════════════════════
    story.append(heading1("4. 시스템 아키텍처"))
    story.append(hr())

    story.append(heading2("4-1. Clean Architecture + MVVM 계층도"))
    story.append(spacer(4))

    # 아키텍처 다이어그램을 테이블로 표현
    arch_style_header = ParagraphStyle('ArchH', fontName='MalgunBold', fontSize=10,
        textColor=white, alignment=TA_CENTER, leading=14)
    arch_style_body = ParagraphStyle('ArchB', fontName='Malgun', fontSize=8.5,
        textColor=black, alignment=TA_CENTER, leading=12)

    arch_data = [
        [Paragraph("UI Layer (View)", arch_style_header)],
        [Paragraph("CameraScreen → OcrResultScreen → SplitScreen → ResultScreen\n"
                   "LiveData / StateFlow 관찰", arch_style_body)],
        [Paragraph("Presentation Layer (ViewModel)", arch_style_header)],
        [Paragraph("CameraViewModel  |  OcrResultViewModel  |  SplitViewModel  |  ResultViewModel\n"
                   "UseCase 호출", arch_style_body)],
        [Paragraph("Domain Layer (UseCase)", arch_style_header)],
        [Paragraph("ParseReceiptUseCase  |  CalculateSplitUseCase  |  ConvertCurrencyUseCase\n"
                   "Repository 인터페이스", arch_style_body)],
        [Paragraph("Data Layer (Repository)", arch_style_header)],
        [Paragraph("OcrRepositoryImpl (ML Kit)  |  ExchangeRateRepositoryImpl (Retrofit)\n"
                   "ReceiptRepositoryImpl (Room DB)", arch_style_body)],
    ]

    arch_colors = [PRIMARY, white, HexColor("#2E86C1"), white,
                   TEAL, white, HexColor("#8E44AD"), white]
    arch_table = Table(arch_data, colWidths=[pw])
    style_cmds = [
        ('FONTNAME', (0, 0), (-1, -1), 'Malgun'),
        ('TOPPADDING', (0, 0), (-1, -1), 8),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 8),
        ('GRID', (0, 0), (-1, -1), 1, white),
        ('VALIGN', (0, 0), (-1, -1), 'MIDDLE'),
    ]
    for i, color in enumerate(arch_colors):
        style_cmds.append(('BACKGROUND', (0, i), (-1, i), color))
    arch_table.setStyle(TableStyle(style_cmds))
    story.append(arch_table)
    story.append(Paragraph("[그림 1] Clean Architecture 4계층 구조", S['caption']))
    story.append(spacer(8))

    story.append(body(
        "<b>계층 분리의 핵심 장점:</b> 각 레이어가 독립적이므로, 예를 들어 OCR 엔진을 "
        "ML Kit에서 Tesseract로 교체하더라도 Domain/Presentation 코드는 <b>한 줄도 변경하지 않아도</b> 됩니다. "
        "이것이 Clean Architecture가 캡스톤 심사에서 높은 점수를 받는 이유입니다."
    ))

    story.append(spacer(10))
    story.append(heading2("4-2. 패키지 구조"))
    pkg_lines = [
        "com.hyeonsu.billsplitter/",
        "  di/              AppModule, NetworkModule     (Hilt DI)",
        "  data/local/      Room DB, Entity, DAO, Prefs  (로컬 저장)",
        "  data/remote/     ExchangeRateApi, DTO         (환율 API)",
        "  data/repository/ Impl 클래스 3개              (Repository 구현)",
        "  domain/model/    MenuItem, Receipt, Currency   (도메인 모델)",
        "  domain/repository/ 인터페이스 4개             (추상화 계약)",
        "  domain/usecase/  Smart/Parse/Calc/Convert      (비즈니스 로직)",
        "  presentation/    6개 화면 (Screen+ViewModel)  (UI 계층)",
        "  util/            Parser, Detector, Preprocessor(유틸리티+OpenCV)",
    ]
    for line in pkg_lines:
        story.append(code_kr(line))
    story.append(Paragraph("[그림 2] 패키지 구조 (총 45개 Kotlin 파일)", S['caption']))
    story.append(PageBreak())

    # ══════════════════════════════
    # 5. 기술 스택
    # ══════════════════════════════
    story.append(heading1("5. 기술 스택 및 선택 근거"))
    story.append(hr())
    story.append(make_table(
        ["영역", "기술", "선택 근거"],
        [
            ["Language", "Kotlin", "2026년 Android 공식 개발 언어, null-safety + coroutines"],
            ["UI", "Jetpack Compose\n(Material3)", "선언형 UI로 상태 관리 간결, Google 권장 최신 프레임워크"],
            ["Architecture", "MVVM +\nClean Architecture", "계층 분리로 유지보수성 확보, 테스트 용이"],
            ["OCR", "Google ML Kit v2\n(on-device)", "네트워크 없이 동작 → 해외에서 데이터 없어도 사용 가능"],
            ["Camera", "CameraX", "기기별 카메라 호환성 자동 처리, API 단순화"],
            ["Local DB", "Room", "SQLite 추상화 ORM, Flow 지원으로 반응형 데이터 관찰"],
            ["Networking", "Retrofit2 +\nMoshi + OkHttp", "Kotlin data class와 자연스러운 JSON 매핑"],
            ["DI", "Hilt", "@Inject 한 줄로 의존성 주입, Android 전용 최적화"],
            ["Async", "Coroutines + Flow", "suspend 함수로 비동기를 동기처럼 작성"],
            ["Image", "Canvas API +\nFileProvider", "정산 결과 이미지 렌더링 → 카카오톡 공유"],
            ["Computer Vision", "OpenCV 4.9", "영수증 원근 보정 + 이진화 → OCR 인식률 향상"],
            ["Generative AI", "Gemini 2.0 Flash\n(REST API)", "Regex 실패 시 LLM 기반 비정형 영수증 파싱 보정"],
            ["Auto Categorizer", "키워드 매핑\n(120+ 한국어)", "영수증 품목 → 8개 카테고리 자동 분류 (가계부)"],
        ],
        col_widths=[pw * 0.18, pw * 0.25, pw * 0.57]
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 5.5. AI 파이프라인
    # ══════════════════════════════
    story.append(heading1("5-2. 3중 AI 파이프라인"))
    story.append(hr())
    story.append(body(
        "BillSplitter는 <b>3가지 AI 기술</b>을 파이프라인으로 연결하여 "
        "영수증 인식 정확도를 극대화합니다."
    ))
    story.append(spacer(6))

    # AI 파이프라인 다이어그램
    ai_data = [
        [Paragraph("1단계: OpenCV (컴퓨터 비전)", arch_style_header)],
        [Paragraph("원근 보정 (getPerspectiveTransform) + 적응형 이진화 (adaptiveThreshold)\n"
                   "→ 비스듬히 찍은 영수증을 정면으로, 글자를 선명하게", arch_style_body)],
        [Paragraph("2단계: ML Kit OCR (on-device ML)", arch_style_header)],
        [Paragraph("전처리된 이미지에서 텍스트 인식 (한국어/영어/일본어)\n"
                   "→ 네트워크 없이 기기에서 직접 인식, 해외에서도 동작", arch_style_body)],
        [Paragraph("3단계: Gemini (생성형 AI)", arch_style_header)],
        [Paragraph("Regex 파싱 실패 시 LLM이 비정형 영수증을 자연어 이해로 파싱\n"
                   "→ 하이브리드 전략: 일반 영수증은 Regex(빠름), 비정형은 AI(정확)", arch_style_body)],
    ]
    ai_colors = [TEAL, white, PRIMARY, white, HexColor("#8E44AD"), white]
    ai_table = Table(ai_data, colWidths=[pw])
    ai_cmds = [
        ('FONTNAME', (0, 0), (-1, -1), 'Malgun'),
        ('TOPPADDING', (0, 0), (-1, -1), 8),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 8),
        ('GRID', (0, 0), (-1, -1), 1, white),
        ('VALIGN', (0, 0), (-1, -1), 'MIDDLE'),
    ]
    for i, color in enumerate(ai_colors):
        ai_cmds.append(('BACKGROUND', (0, i), (-1, i), color))
    ai_table.setStyle(TableStyle(ai_cmds))
    story.append(ai_table)
    story.append(Paragraph("[그림 3] 3중 AI 파이프라인 흐름도", S['caption']))
    story.append(spacer(8))

    story.append(heading2("하이브리드 파싱 전략 (SmartParseReceiptUseCase)"))
    story.append(body(
        "<b>1차 시도 — Regex 파싱:</b> 정규표현식으로 메뉴-가격을 추출합니다. "
        "일반적인 영수증은 이 단계에서 성공하며, 네트워크 호출 없이 즉시 결과를 반환합니다."
    ))
    story.append(body(
        "<b>2차 시도 — LLM 보정:</b> Regex로 메뉴가 2개 미만 추출되면, "
        "Gemini API에 OCR 텍스트를 전달하여 AI 기반 파싱을 수행합니다. "
        "LLM 자체 신뢰도(confidence)가 0.7 이상이면 LLM 결과를 사용합니다."
    ))
    story.append(body(
        "<b>폴백:</b> LLM도 실패하면 Regex 결과를 그대로 반환합니다. "
        "이 3단계 폴백 전략으로 어떤 상황에서도 결과를 제공합니다."
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 6. 핵심 알고리즘
    # ══════════════════════════════
    story.append(heading1("6. 핵심 알고리즘 — 가중 분배 공식"))
    story.append(hr())
    story.append(body(
        "이것이 이 앱의 <b>심장</b>이자, N빵과의 <b>결정적 차별점</b>입니다. "
        "CalculateSplitUseCase 클래스가 이 공식을 구현합니다."
    ))
    story.append(spacer(8))

    story.append(formula(
        "개인세금 = 전체세금 x (내 소계 / 전체 소계)"
    ))
    story.append(formula(
        "개인팁 = 전체팁 x (내 소계 / 전체 소계)"
    ))
    story.append(formula(
        "개인할인 = 전체할인 x (내 소계 / 전체 소계)  [차감]"
    ))
    story.append(spacer(4))
    story.append(formula(
        "최종금액 = (소계 + 세금 + 팁 - 할인) x 환율 x (1 + 카드수수료율)"
    ))
    story.append(spacer(10))

    story.append(heading2("구체적 예시"))
    story.append(body("4명이 미국 식당에서 식사. 전체 Subtotal $100, Tax $8, Tip 18%($18)"))
    story.append(spacer(4))
    story.append(make_table(
        ["참가자", "먹은 메뉴", "소계", "비율", "세금 분담", "팁 분담", "합계(USD)", "합계(KRW)"],
        [
            ["현수", "Steak $35", "$35", "35%", "$2.80", "$6.30", "$44.10", "₩60,858"],
            ["민지", "Pasta $20", "$20", "20%", "$1.60", "$3.60", "$25.20", "₩34,776"],
            ["재원", "Burger $15\nBeer $10", "$25", "25%", "$2.00", "$4.50", "$31.50", "₩43,470"],
            ["수빈", "Salad $20", "$20", "20%", "$1.60", "$3.60", "$25.20", "₩34,776"],
        ],
        col_widths=[pw*0.08, pw*0.14, pw*0.08, pw*0.08, pw*0.11, pw*0.11, pw*0.15, pw*0.15]
    ))
    story.append(spacer(4))
    story.append(body_sm(
        "* 환율 1 USD = 1,380 KRW, 카드수수료 0% 가정. N빵이었다면 1인당 $31.50 (₩43,470)"
    ))
    story.append(body(
        "<b>현수는 N빵 대비 ₩17,388 더 내고, 민지는 ₩8,694 덜 냅니다.</b> "
        "이 차이가 가중 분배의 공정성입니다."
    ))
    story.append(spacer(6))

    story.append(heading2("공동 메뉴 처리"))
    story.append(body(
        "감자튀김($10)을 현수+민지가 나눠 먹은 경우: 각자 $5씩 소계에 반영. "
        "공동 메뉴의 assignedTo 리스트에 두 사람의 ID가 들어가고, "
        "price / assignedTo.size로 n등분합니다."
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 7. 뼈대 코드
    # ══════════════════════════════
    story.append(heading1("7. 뼈대 코드 (핵심 발췌)"))
    story.append(hr())
    story.append(body(
        "이 섹션에서는 BillSplitter의 핵심 비즈니스 로직 3가지를 코드와 함께 설명합니다. "
        "각 코드는 실제 앱에서 동작하는 핵심 부분만 발췌한 것이며, "
        "주석으로 단계별 처리 과정을 표시했습니다."
    ))
    story.append(spacer(8))

    story.append(heading2("7-1. CalculateSplitUseCase — 가중 분배 계산기"))
    story.append(body_sm("domain/usecase/CalculateSplitUseCase.kt"))
    story.append(spacer(4))
    story.append(body(
        "<b>무엇을 하는 코드인가?</b><br/>"
        "영수증의 메뉴, 세금, 팁, 할인을 받아서 각 참가자가 '자기가 먹은 비율'만큼 "
        "공정하게 분담금을 계산해주는 클래스입니다."
    ))
    story.append(spacer(2))
    story.append(body(
        "<b>왜 이렇게 짰는가?</b><br/>"
        "기존 N빵 앱은 총액을 사람 수로 단순 나눕니다. "
        "하지만 한 명이 8,000원짜리 파스타를 시키고 다른 사람이 45,000원짜리 스테이크를 시켰다면 "
        "N빵은 불공정합니다. 이 코드는 <b>'내 소계 / 전체 소계'</b> 비율을 구해서 "
        "세금·팁·할인까지 비례 배분합니다."
    ))
    story.append(spacer(2))
    story.append(body(
        "<b>처리 흐름 (5단계):</b><br/>"
        "① 참가자별 소계 계산 → ② 세금/팁/할인 총액 결정 → "
        "③ 환율 조회 (해외 영수증) → ④ 비율에 따라 세금/팁/할인 분배 → "
        "⑤ 원화 변환 + 카드수수료 적용 + 올림 처리"
    ))
    story.append(spacer(4))
    code_lines_calc = [
        "class CalculateSplitUseCase @Inject constructor(",
        "    private val exchangeRateRepository: ExchangeRateRepository",
        ") {",
        "    suspend operator fun invoke(",
        "        receipt: Receipt, participants: List&lt;Participant&gt;,",
        "        menuItems: List&lt;MenuItem&gt;, tipPercent: Double = 0.0,",
        "        cardFeePercent: Double = 0.0,",
        "        targetCurrency: Currency = Currency.KRW",
        "    ): List&lt;SplitResult&gt; {",
        "",
        "        // ═══ [1단계] 각 참가자별 소계(subtotal) 계산 ═══",
        "        // 공동 메뉴인 경우: 가격을 배정 인원수로 나눔",
        "        // 예: 스테이크(50,000원, 혼자)→50,000 + 피자(30,000원, 3명)→10,000",
        "        //     → A의 소계 = 60,000원",
        "        val participantSubtotals = participants.associate { p -&gt;",
        "            p.id to menuItems.filter { p.id in it.assignedTo }",
        "                .sumOf { it.price / it.assignedTo.size }",
        "        }",
        "",
        "        // 전체 소계 합산 (0이면 아무 메뉴도 배정 안 된 상태)",
        "        val totalSubtotal = participantSubtotals.values.sum()",
        "        if (totalSubtotal == 0.0) return emptyList()",
        "",
        "        // ═══ [2단계] 세금, 팁, 할인 총액 결정 ═══",
        "        val taxTotal = receipt.taxAmount",
        "        val tipTotal = if (tipPercent &gt; 0) {",
        "            // 사용자가 팁 비율을 직접 입력한 경우",
        "            totalSubtotal * (tipPercent / 100.0)",
        "        } else {",
        "            receipt.tipAmount ?: 0.0  // 영수증에 포함된 팁",
        "        }",
        "        val discountTotal = receipt.discountAmount",
        "",
        "        // ═══ [3단계] 환율 조회 (해외 영수증만) ═══",
        "        // 같은 통화(KRW→KRW)이면 API 호출 생략",
        "        val exchangeRate = if (receipt.currency != targetCurrency) {",
        "            exchangeRateRepository.getRate(",
        "                receipt.currency.code, targetCurrency.code)",
        "        } else null",
        "",
        "        // ═══ [4단계] 가중 비례 분배 (핵심 공식!) ═══",
        "        return participants.map { participant -&gt;",
        "            val mySubtotal = participantSubtotals[participant.id] ?: 0.0",
        "",
        "            // 가중 분배 비율 = 내 소계 / 전체 소계",
        "            // 예: 전체 100,000원 중 A=60,000 → myRatio=0.6 (60%)",
        "            val myRatio = mySubtotal / totalSubtotal",
        "",
        "            // 세금 가중 분배: 전체 세금 10,000 × 0.6 = 6,000원",
        "            val myTaxShare = taxTotal * myRatio",
        "            // 팁 가중 분배: 전체 팁 15,000 × 0.6 = 9,000원",
        "            val myTipShare = tipTotal * myRatio",
        "            // 할인 가중 분배 (차감): 전체 할인 5,000 × 0.6 = 3,000원",
        "            val myDiscountShare = discountTotal * myRatio",
        "",
        "            // 원본 통화 합계 = 소계 + 세금 + 팁 - 할인",
        "            val totalInOriginal = mySubtotal + myTaxShare",
        "                + myTipShare - myDiscountShare",
        "",
        "            // ═══ [5단계] 원화 변환 + 카드수수료 ═══",
        "            // 예: $53.33 × 1350.0 × 1.01 = ₩72,689 → 올림 → ₩72,690",
        "            val totalInKRW = if (exchangeRate != null) {",
        "                val converted = totalInOriginal * exchangeRate",
        "                converted * (1 + cardFeePercent / 100.0)",
        "            } else totalInOriginal",
        "",
        "            // ceil 올림 이유: 내림하면 합산 시 부족분 발생",
        "            SplitResult(",
        "                ...",
        "                totalInKRW = ceil(totalInKRW).toLong().toDouble()",
        "            )",
        "        }",
        "    }",
        "}",
    ]
    for line in code_lines_calc:
        story.append(code_line(line) if line.strip() else spacer(2))
    story.append(spacer(8))

    story.append(heading2("7-2. ReceiptParser — OCR 텍스트 파싱 엔진"))
    story.append(body_sm("util/ReceiptParser.kt"))
    story.append(spacer(4))
    story.append(body(
        "<b>무엇을 하는 코드인가?</b><br/>"
        "ML Kit OCR이 인식한 텍스트 줄(line)들을 분석해서 "
        "'메뉴명+가격', '세금', '할인'으로 분류하는 파서입니다. "
        "영수증에는 메뉴 외에도 매장 주소, 전화번호, 합계 등 불필요한 정보가 많은데, "
        "이 코드가 메뉴 항목만 정확하게 골라냅니다."
    ))
    story.append(spacer(2))
    story.append(body(
        "<b>왜 이렇게 짰는가?</b><br/>"
        "영수증 형식은 나라와 가게마다 천차만별입니다. "
        "정규표현식(Regex)으로 $, ¥, €, ₩ 등 다국어 통화 기호와 가격 패턴을 매칭하고, "
        "세금/할인 키워드(tax, 부가세, 消費税 등)를 필터링하여 메뉴만 남깁니다."
    ))
    story.append(spacer(2))
    story.append(body(
        "<b>처리 흐름 (4단계):</b><br/>"
        "OCR 텍스트 라인 수신 → ① 통화 기호 감지($→USD) → "
        "② 할인 라인 분리(할인, coupon 등) → ③ 세금/합계 라인 분리(tax, 부가세 등) → "
        "④ 남은 라인에서 메뉴명+가격 추출"
    ))
    story.append(spacer(4))
    code_lines_parser = [
        "object ReceiptParser {",
        "",
        "    // [가격 추출 정규표현식] 다국어 통화 기호 + 숫자 패턴 매칭",
        "    // 매칭 예: \"$12.99\", \"¥1,280\", \"₩15,000\", \"15,000원\"",
        "    // [$¥€₩]? → 통화 기호 (선택적, 0~1개)",
        "    // (\\d{1,3}...) → 숫자 캡처 그룹 (천 단위 콤마/소수점 포함)",
        "    private val PRICE_REGEX = Regex(",
        "        \"\"\"[$¥€₩]?\\s*(\\d{1,3}(?:[,.]?\\d{3})*(?:\\.\\d{1,2})?)\"\"\"",
        "    )",
        "",
        "    // [세금/합계 키워드] 메뉴가 아닌 부가 정보 라인 식별용",
        "    // 다국어: 영어(tax, total), 한국어(부가세, 합계), 일본어(消費税)",
        "    private val TAX_KEYWORDS = listOf(",
        "        \"tax\", \"vat\", \"부가세\", \"세금\", \"消費税\",",
        "        \"subtotal\", \"total\", \"합계\", \"소계\", \"tip\", \"봉사료\"",
        "    )",
        "",
        "    // [할인 키워드] 설계 문서 보완으로 추가된 할인 감지 기능",
        "    private val DISCOUNT_KEYWORDS = listOf(",
        "        \"할인\", \"discount\", \"쿠폰\", \"coupon\", \"dc\", \"적립\"",
        "    )",
        "",
        "    // [메인 파싱 함수] OCR 라인 → 구조화된 ParseResult",
        "    // 처리 흐름: 빈줄 필터링 → 통화감지 → 할인분리 → 세금분리 → 메뉴추출",
        "    fun parse(ocrLines: List&lt;OcrLine&gt;): ParseResult {",
        "        val menuItems = mutableListOf&lt;MenuItem&gt;()",
        "        var detectedTax: Double? = null",
        "        var detectedDiscount: Double? = null  // 여러 할인이면 누적",
        "        var detectedCurrency: Currency = Currency.KRW  // 기본: 원화",
        "",
        "        for (line in ocrLines) {",
        "            val text = line.text.trim()",
        "            if (text.length &lt; 2) continue  // 2자 미만 스킵",
        "",
        "            // Step 1: 통화 기호 자동 감지",
        "            // $ → USD, ¥/円 → JPY, € → EUR",
        "            when {",
        "                text.contains(\"$\") -&gt; detectedCurrency = Currency.USD",
        "                text.contains(\"¥\") -&gt; detectedCurrency = Currency.JPY",
        "                text.contains(\"€\") -&gt; detectedCurrency = Currency.EUR",
        "            }",
        "",
        "            // Step 2: 할인 라인 분리 → 메뉴로 처리하지 않음",
        "            if (DISCOUNT_KEYWORDS.any { text.lowercase().contains(it) }) {",
        "                val price = extractPrice(text)",
        "                if (price != null) detectedDiscount =",
        "                    (detectedDiscount ?: 0.0) + price",
        "                continue  // 다음 라인으로",
        "            }",
        "",
        "            // Step 3: 세금/합계 라인 분리",
        "            if (TAX_KEYWORDS.any { text.lowercase().contains(it) }) {",
        "                // tax/부가세 → detectedTax, total/합계 → detectedTotal",
        "                continue",
        "            }",
        "",
        "            // Step 4: 메뉴명 + 가격 추출",
        "            // 위의 필터를 통과한 라인만 메뉴 항목으로 간주",
        "            val price = extractPrice(text) ?: continue",
        "            val menuName = text.replace(PRICE_REGEX, \"\").trim()",
        "            if (menuName.isNotBlank() &amp;&amp; price &gt; 0)",
        "                menuItems.add(MenuItem(name=menuName, price=price))",
        "        }",
        "        return ParseResult(menuItems, detectedTax, ...)",
        "    }",
        "",
        "    // [가격 추출 헬퍼] \"₩4,500\" → 4500.0, \"$12.99\" → 12.99",
        "    private fun extractPrice(text: String): Double? =",
        "        PRICE_REGEX.find(text)?.groupValues?.get(1)",
        "            ?.replace(\",\", \"\")?.toDoubleOrNull()",
        "}",
    ]
    for line in code_lines_parser:
        story.append(code_line(line) if line.strip() else spacer(2))
    story.append(spacer(8))

    story.append(heading2("7-3. ExchangeRateRepositoryImpl — 3단계 환율 조회"))
    story.append(body_sm("data/repository/ExchangeRateRepositoryImpl.kt"))
    story.append(spacer(4))
    story.append(body(
        "<b>무엇을 하는 코드인가?</b><br/>"
        "해외 영수증의 외화 금액을 원화(KRW)로 변환하기 위해 "
        "실시간 환율을 조회하는 저장소입니다. "
        "네트워크가 안 되는 해외 환경(비행기 모드 등)에서도 "
        "정산이 가능하도록 3단계 안전장치를 설계했습니다."
    ))
    story.append(spacer(2))
    story.append(body(
        "<b>3단계 전략:</b><br/>"
        "① <b>메모리 캐시</b> — 30분 이내에 같은 통화 조회 시 API 호출 없이 즉시 반환 "
        "(식사 중 반복 조회 최적화)<br/>"
        "② <b>API 호출</b> — open.er-api.com에서 실시간 환율 가져옴<br/>"
        "③ <b>오프라인 Fallback</b> — 네트워크 실패 시 하드코딩된 대략 환율 사용 "
        "(USD=1,380원, JPY=9.2원 등). UI에 '대략적 환율' 경고 표시"
    ))
    story.append(spacer(4))
    code_lines_rate = [
        "class ExchangeRateRepositoryImpl @Inject constructor(",
        "    private val api: ExchangeRateApi  // Hilt가 Retrofit 클라이언트 주입",
        ") : ExchangeRateRepository {",
        "",
        "    // 메모리 캐시: Key=\"USD_KRW\", Value=Pair(저장시각, 환율값)",
        "    private val cache = mutableMapOf&lt;String, Pair&lt;Long, Double&gt;&gt;()",
        "    // 캐시 유효시간: 30분 (식사 정산 시간 고려한 적절한 간격)",
        "    private val CACHE_DURATION = 30 * 60 * 1000L",
        "",
        "    override suspend fun getRate(from: String, to: String): Double {",
        "        val key = \"${from}_$to\"",
        "",
        "        // [1단계] 캐시 확인 — 30분 이내면 즉시 반환 (API 호출 절약)",
        "        val cached = cache[key]",
        "        if (cached != null &amp;&amp;",
        "            System.currentTimeMillis() - cached.first &lt; CACHE_DURATION)",
        "            return cached.second",
        "",
        "        // [2단계] API 호출 — open.er-api.com에서 실시간 환율",
        "        return try {",
        "            val response = api.getLatestRates(from)",
        "            val rate = response.rates[to]",
        "                ?: throw Exception(\"Rate not found\")",
        "            cache[key] = System.currentTimeMillis() to rate  // 캐시 저장",
        "            rate",
        "        } catch (e: Exception) {",
        "            // [3단계] 오프라인 fallback — 하드코딩 대략적 환율",
        "            // → UI에 \"대략적 환율 사용 중\" 경고 배너 표시",
        "            getFallbackRate(from, to)",
        "        }",
        "    }",
        "",
        "    // [오프라인 Fallback 환율] 비행기 모드/API 장애 시 최후의 수단",
        "    // 주요 통화→KRW만 지원, 그 외 1:1 처리",
        "    private fun getFallbackRate(from: String, to: String): Double {",
        "        val toKRW = mapOf(",
        "            \"USD\" to 1380.0, \"JPY\" to 9.2, \"EUR\" to 1500.0",
        "        )",
        "        return when {",
        "            to == \"KRW\" -&gt; toKRW[from] ?: 1.0",
        "            from == \"KRW\" -&gt; 1.0 / (toKRW[to] ?: 1.0)",
        "            else -&gt; 1.0",
        "        }",
        "    }",
        "}",
    ]
    for line in code_lines_rate:
        story.append(code_line(line) if line.strip() else spacer(2))
    story.append(PageBreak())

    # ══════════════════════════════
    # 8. 영수증 OCR 가계부 (자동 분류 + 시각화)
    # ══════════════════════════════
    story.append(heading1("8. 영수증 OCR 가계부 (자동 분류 + 시각화)"))
    story.append(hr())

    story.append(body(
        "<b>BillSplitter</b>는 단순 정산에서 끝나지 않습니다. "
        "영수증 OCR로 인식한 개별 품목을 <b>8개 카테고리로 자동 분류</b>하고, "
        "월별 지출을 <b>도넛 차트 + 카테고리 바</b>로 시각화하는 가계부 기능을 제공합니다."
    ))
    story.append(spacer(8))

    story.append(heading2("8-1. 자동 분류 시스템 (AutoCategorizer)"))
    story.append(body(
        "120개 이상의 한국어 키워드를 매핑하여 영수증 품목명에서 카테고리를 자동 추론합니다. "
        "예: '아메리카노' → 카페/음료, '김치찌개' → 식비, '택시' → 교통"
    ))
    story.append(spacer(4))

    story.append(make_table(
        ["카테고리", "아이콘", "키워드 예시", "차트 색상"],
        [
            ["식비", "🍚", "김치찌개, 비빔밥, 삼겹살, 치킨 ...", "#FF6B6B"],
            ["카페/음료", "☕", "아메리카노, 라떼, 카푸치노 ...", "#FFA94D"],
            ["교통", "🚌", "택시, 버스, 지하철, 주유 ...", "#51CF66"],
            ["쇼핑", "🛍️", "의류, 신발, 가방, 악세사리 ...", "#339AF0"],
            ["생활", "🏠", "세제, 휴지, 샴푸, 칫솔 ...", "#845EF7"],
            ["여가", "🎬", "영화, 노래방, 볼링, 게임 ...", "#F06595"],
            ["건강/의료", "🏥", "병원, 약국, 헬스, 진료 ...", "#20C997"],
            ["기타", "📋", "분류 불가 항목", "#868E96"],
        ],
        col_widths=[pw * 0.15, pw * 0.1, pw * 0.5, pw * 0.25]
    ))
    story.append(spacer(8))

    story.append(heading2("8-2. 핵심 코드 — AutoCategorizer"))
    story.append(body_sm("util/AutoCategorizer.kt"))
    code_lines_categorizer = [
        "// 120+ 한국어 키워드 → 8개 카테고리 자동 매핑",
        "object AutoCategorizer {",
        "    // 카테고리별 키워드 맵 (키워드가 품목명에 포함되면 해당 카테고리)",
        "    private val categoryKeywords: Map&lt;ExpenseCategory, List&lt;String&gt;&gt; = mapOf(",
        "        FOOD to listOf(\"밥\", \"김치\", \"찌개\", \"비빔밥\", \"삼겹살\", ...),",
        "        CAFE to listOf(\"커피\", \"아메리카노\", \"라떼\", \"카푸치노\", ...),",
        "        TRANSPORT to listOf(\"택시\", \"버스\", \"지하철\", \"주유\", ...),",
        "        // ... 나머지 카테고리",
        "    )",
        "",
        "    fun categorize(itemName: String): ExpenseCategory {",
        "        val lower = itemName.lowercase()",
        "        // 키워드 매칭: 품목명에 키워드가 포함되면 해당 카테고리 반환",
        "        for ((category, keywords) in categoryKeywords) {",
        "            if (keywords.any { it in lower }) return category",
        "        }",
        "        return ExpenseCategory.OTHER  // 매칭 실패 시 기타",
        "    }",
        "}",
    ]
    for line in code_lines_categorizer:
        story.append(code_line(line) if line.strip() else spacer(2))
    story.append(spacer(8))

    story.append(heading2("8-3. 가계부 화면 구성"))
    story.append(body(
        "Jetpack Compose + Canvas API로 도넛 차트를 직접 그려서 "
        "외부 차트 라이브러리 없이 시각화를 구현했습니다."
    ))
    story.append(spacer(4))

    story.append(make_table(
        ["화면 요소", "구현 방식", "설명"],
        [
            ["월 선택", "◀ ▶ 네비게이션", "YearMonth 기반 이전/다음 월 이동"],
            ["총 지출액", "primaryContainer 카드", "월 총액을 큰 숫자로 표시"],
            ["카테고리 바", "Box + animateContentSize", "비율만큼 바 길이 동적 조절"],
            ["도넛 차트", "Compose Canvas drawArc", "카테고리별 비율 호(arc)로 시각화"],
            ["지출 내역", "LazyColumn + items", "품목명 + 카테고리 + 금액 리스트"],
        ],
        col_widths=[pw * 0.2, pw * 0.3, pw * 0.5]
    ))
    story.append(spacer(8))

    story.append(heading2("8-4. 데이터 흐름"))
    story.append(body(
        "영수증 스캔 → OCR 인식 → 품목 자동 분류 → Room DB 저장 → "
        "Flow로 실시간 UI 업데이트. "
        "ViewModel에서 combine()으로 3개 Flow(총액, 카테고리 합계, 지출 내역)를 "
        "하나의 UI 상태로 합성합니다."
    ))
    story.append(spacer(4))

    code_lines_budget_vm = [
        "// BudgetViewModel — 3개 Flow를 combine하여 실시간 UI 상태 합성",
        "combine(",
        "    expenseRepository.getMonthlyTotal(yearMonth),    // 월 총액",
        "    expenseRepository.getCategorySummary(yearMonth), // 카테고리별 합계",
        "    expenseRepository.getByMonth(yearMonth)          // 지출 내역 리스트",
        ") { total, summary, expenses -&gt;",
        "    BudgetUiState(",
        "        monthlyTotal = total,",
        "        categorySummary = summary,",
        "        expenses = expenses,",
        "        isLoading = false",
        "    )",
        "}.collect { state -&gt; _uiState.value = state }",
    ]
    for line in code_lines_budget_vm:
        story.append(code_line(line) if line.strip() else spacer(2))

    story.append(PageBreak())

    # ══════════════════════════════
    # 9. 차별화 분석
    # ══════════════════════════════
    story.append(heading1("9. 차별화 분석 — 기존 앱과 비교"))
    story.append(hr())
    story.append(make_table(
        ["기능", "토스/카카오", "Splitwise", "Bill-Splitter"],
        [
            ["N빵 계산", "O", "O", "O"],
            ["메뉴별 개별 배분", "X", "수동 입력", "OCR 자동 인식"],
            ["세금/팁 가중 분배", "X", "X", "O (핵심 공식)"],
            ["해외 환율 자동 변환", "X", "수동 입력", "실시간 API"],
            ["해외카드 수수료 반영", "X", "X", "O (커스텀 설정)"],
            ["통화 자동 감지", "X", "X", "OCR 기호 감지"],
            ["할인/쿠폰 비례 배분", "X", "X", "O"],
            ["영수증 히스토리", "X", "O", "O (Room DB)"],
            ["오프라인 OCR", "해당없음", "해당없음", "O (on-device ML Kit)"],
        ],
        col_widths=[pw * 0.28, pw * 0.18, pw * 0.18, pw * 0.36]
    ))
    story.append(spacer(8))
    story.append(body(
        "<b>핵심 차별점 요약:</b> 기존 앱들은 금액을 수동 입력해야 하고, 세금/팁 가중 분배 기능이 없습니다. "
        "Bill-Splitter는 OCR 자동 인식 + 가중 분배 공식 + 실시간 환율 + 카드수수료를 "
        "<b>올인원으로 제공</b>하는 유일한 앱입니다."
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 10. 에러 핸들링
    # ══════════════════════════════
    story.append(heading1("10. 에러 핸들링 & 엣지 케이스"))
    story.append(hr())
    story.append(body(
        "실제 서비스 품질을 결정하는 것은 핵심 기능이 아니라 <b>엣지 케이스 처리</b>입니다. "
        "다음 상황들을 모두 코드 레벨에서 처리하였습니다."
    ))
    story.append(spacer(6))
    story.append(make_table(
        ["상황", "처리 방식"],
        [
            ["OCR 인식 실패", "빈 결과 → '메뉴를 인식하지 못했습니다' 안내 → 수동 입력 모드 전환"],
            ["가격 0개 파싱", "메뉴명만 있고 가격 없음 → 수동 가격 입력 안내"],
            ["환율 API 실패", "하드코딩 fallback 환율 사용 + '오프라인 환율 적용 중' 경고 배너"],
            ["메뉴 미배정", "정산 시 '배정되지 않은 메뉴가 N개 있습니다' 경고 + 버튼 비활성화"],
            ["총액 불일치", "메뉴 합계 vs Total 5% 이상 차이 → 경고 다이얼로그"],
            ["참가자 0명", "'계산하기' 버튼 비활성화 + 안내 메시지"],
            ["반올림 오차", "원 단위 올림(ceil) 처리로 1원 미만 오차 최소화"],
        ],
        col_widths=[pw * 0.25, pw * 0.75]
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 11. 테스트 전략
    # ══════════════════════════════
    story.append(heading1("11. 테스트 전략"))
    story.append(hr())
    story.append(make_table(
        ["테스트 유형", "대상", "도구"],
        [
            ["Unit Test", "ReceiptParser, CalculateSplitUseCase, CurrencyDetector", "JUnit5 + MockK"],
            ["Integration Test", "Room DB DAO (삽입/조회/삭제)", "AndroidX Test + in-memory DB"],
            ["UI Test", "드래그앤드롭 Flow, OCR 수동 보정", "Compose UI Test"],
            ["E2E Test", "카메라 → OCR → 배분 → 결과 전체 흐름", "Espresso + CameraX Test"],
        ],
        col_widths=[pw * 0.2, pw * 0.45, pw * 0.35]
    ))
    story.append(spacer(8))

    story.append(heading2("테스트 우선순위"))
    story.append(bullet("<b>1순위:</b> CalculateSplitUseCase — 가중 분배 공식 정확성 (핵심 비즈니스 로직)"))
    story.append(bullet("<b>2순위:</b> ReceiptParser — 다양한 영수증 형태에 대한 파싱 정확도"))
    story.append(bullet("<b>3순위:</b> Room DAO — 데이터 영속성 검증"))
    story.append(bullet("<b>4순위:</b> UI 인터랙션 — 메뉴 배정/해제/공동 메뉴 동작"))
    story.append(spacer(8))

    story.append(heading2("커버리지 목표"))
    story.append(make_table(
        ["레이어", "목표 커버리지", "근거"],
        [
            ["Domain + Util", "80% 이상", "핵심 비즈니스 로직 — 계산 오류는 앱 신뢰도 직결"],
            ["Data", "60% 이상", "Repository, DAO — 데이터 정합성 보장"],
            ["Presentation", "주요 시나리오", "메뉴 배정, 결과 표시 등 핵심 인터랙션"],
        ],
        col_widths=[pw * 0.25, pw * 0.25, pw * 0.5]
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 12. 화면 흐름
    # ══════════════════════════════
    story.append(heading1("12. 화면 흐름 & UI 설계"))
    story.append(hr())

    flow_data = [
        [Paragraph("<b>[1] 홈 화면</b>", S['td']),
         Paragraph("새 정산 시작 / 히스토리 조회\n앱의 핵심 가치 '영수증 한 장이면 끝' 전달", S['td'])],
        [Paragraph("<b>[2] 카메라 촬영</b>", S['td']),
         Paragraph("CameraX 프리뷰 + 촬영 버튼 + 갤러리 선택\nMAXIMIZE_QUALITY 모드로 OCR 정확도 확보", S['td'])],
        [Paragraph("<b>[3] OCR 결과 확인</b>", S['td']),
         Paragraph("메뉴명/가격 리스트 + 수동 보정(탭하여 수정)\n통화 자동 감지 + 총액 불일치 경고", S['td'])],
        [Paragraph("<b>[4] 드래그 앤 드롭</b>", S['td']),
         Paragraph("참가자 추가 + 메뉴 탭하여 배정\n공동 메뉴 다중 선택 + 실시간 소계 대시보드", S['td'])],
        [Paragraph("<b>[5] 최종 결과</b>", S['td']),
         Paragraph("참가자별 상세 내역 카드 + vs N빵 비교\n해외 모드: 팁/수수료 설정 + 환율 적용", S['td'])],
        [Paragraph("<b>[6] 히스토리</b>", S['td']),
         Paragraph("과거 정산 기록 리스트 (Room + Flow)\n삭제 확인 다이얼로그", S['td'])],
    ]
    flow_table = Table(flow_data, colWidths=[pw * 0.3, pw * 0.7])
    flow_table.setStyle(TableStyle([
        ('FONTNAME', (0, 0), (-1, -1), 'Malgun'),
        ('GRID', (0, 0), (-1, -1), 0.5, MID_GRAY),
        ('TOPPADDING', (0, 0), (-1, -1), 8),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 8),
        ('LEFTPADDING', (0, 0), (-1, -1), 8),
        ('BACKGROUND', (0, 0), (0, -1), LIGHT_BG),
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
        ('ROWBACKGROUNDS', (1, 0), (1, -1), [white, LIGHT_GRAY]),
    ]))
    story.append(flow_table)
    story.append(Paragraph("[표] 6개 화면의 구성 및 핵심 기능", S['caption']))
    story.append(spacer(8))

    story.append(body(
        "<b>화면 전환:</b> Jetpack Navigation Compose를 사용하며, "
        "Screen sealed class로 Route를 타입 안전하게 관리합니다. "
        "결과 화면에서 '저장' 시 popUpTo로 중간 스택을 모두 제거하고 홈으로 복귀합니다."
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 13. 로드맵
    # ══════════════════════════════
    story.append(heading1("13. 14주 개발 로드맵"))
    story.append(hr())
    story.append(make_table(
        ["주차", "마일스톤", "산출물"],
        [
            ["1-2주", "프로젝트 셋업 + 아키텍처 구성", "Hilt DI, Navigation, 패키지 구조, Git"],
            ["3-4주", "CameraX + ML Kit OCR 연동", "카메라 촬영 → 텍스트 추출 동작 확인"],
            ["5-6주", "정규표현식 파싱 + 수동 보정 UI", "메뉴/가격 분리, OCR 결과 편집 화면"],
            ["7-8주", "드래그 앤 드롭 UI + 참가자 관리", "메뉴 배분 인터랙션 완성"],
            ["9-10주", "가중 분배 엔진 + 환율 API", "세금/팁/환율/수수료 계산 로직"],
            ["11-12주", "결과 화면 + 이미지 공유 + 히스토리", "정산 리포트, 카카오톡 공유, 기록 저장"],
            ["13주", "다크 모드 + UI 폴리싱 + 엣지 케이스", "최종 디자인, 버그 픽스"],
            ["14주", "발표 준비 + 시연 리허설", "발표자료, 시연 시나리오, README"],
        ],
        col_widths=[pw * 0.12, pw * 0.38, pw * 0.5]
    ))
    story.append(PageBreak())

    # ══════════════════════════════
    # 14. 완성도 평가
    # ══════════════════════════════
    story.append(heading1("14. 완성도 평가 & 향후 발전 방향"))
    story.append(hr())

    story.append(heading2("14-1. 현재 완성도"))
    story.append(make_table(
        ["평가 항목", "상태", "설명"],
        [
            ["아키텍처 설계", "완료", "Clean Architecture + MVVM 4계층 분리, Hilt DI"],
            ["전체 뼈대 코드", "완료", "53개 Kotlin 파일 — 모든 레이어 코드 작성"],
            ["핵심 비즈니스 로직", "완료", "가중 분배 공식, OCR 파싱, 환율 캐시"],
            ["3중 AI 파이프라인", "완료", "OpenCV 전처리 + ML Kit OCR + Gemini LLM 보정"],
            ["OCR 가계부", "완료", "120+ 키워드 자동 분류 + 도넛 차트 + 월별 시각화"],
            ["UI 화면 (7개)", "완료", "Compose 기반 전체 화면 구현 (가계부 포함)"],
            ["빌드 설정", "완료", "build.gradle, Manifest, ProGuard, 리소스"],
            ["에러 핸들링", "설계 완료", "7가지 엣지 케이스 코드 레벨 처리"],
            ["테스트 전략", "설계 완료", "Unit / Integration / UI / E2E 계획 수립"],
            ["발표자료", "완료", "10장 슬라이드 스크립트 + 시연 시나리오"],
        ],
        col_widths=[pw * 0.25, pw * 0.15, pw * 0.6]
    ))
    story.append(spacer(10))

    story.append(heading2("14-2. 향후 발전 방향"))
    story.append(bullet(
        "<b>OCR 정확도 고도화</b> — OpenCV 전처리 파라미터 튜닝 + "
        "ML Kit confidence 기반 저품질 라인 자동 재촬영 요청"
    ))
    story.append(bullet(
        "<b>LLM 프롬프트 최적화</b> — 영수증 유형별(한식/일식/양식) 특화 프롬프트로 "
        "Gemini 파싱 정확도 향상. Few-shot 예시 추가"
    ))
    story.append(bullet(
        "<b>멀티 영수증 합산</b> — 1차, 2차, 3차까지 간 날 영수증을 하나의 정산 세션으로. "
        "Session 도메인 모델 도입"
    ))
    story.append(bullet(
        "<b>Firebase 그룹 링크</b> — Dynamic Link로 친구에게 정산 페이지 URL 공유. "
        "앱 미설치 시 웹 뷰 제공"
    ))
    story.append(bullet(
        "<b>참가자 프리셋</b> — '항상 가는 멤버' 저장. "
        "Room Entity + SharedPreferences로 구현"
    ))
    story.append(spacer(20))

    # 하단 마무리
    story.append(hr())
    story.append(spacer(8))
    story.append(Paragraph(
        "본 보고서는 Bill-Splitter 캡스톤 디자인 프로젝트의 설계 및 구현 현황을 정리한 문서입니다.",
        ParagraphStyle('Footer', fontName='Malgun', fontSize=9, textColor=TEXT_GRAY, alignment=TA_CENTER)
    ))
    story.append(Paragraph(
        "2026년 3월 | 개발자: 현수",
        ParagraphStyle('Footer2', fontName='Malgun', fontSize=9, textColor=TEXT_GRAY, alignment=TA_CENTER)
    ))

    # ── 페이지 번호 추가 함수 ──
    def add_page_number(canvas, doc):
        page_num = canvas.getPageNumber()
        if page_num > 1:  # 표지 제외
            canvas.saveState()
            canvas.setFont('Malgun', 8)
            canvas.setFillColor(TEXT_GRAY)
            canvas.drawCentredString(A4[0] / 2, 1.2 * cm, f"- {page_num - 1} -")
            # 헤더
            canvas.setFont('Malgun', 7)
            canvas.drawString(2.2 * cm, A4[1] - 1.2 * cm, "Bill-Splitter | 캡스톤 발표 보고서")
            canvas.setStrokeColor(MID_GRAY)
            canvas.setLineWidth(0.5)
            canvas.line(2.2 * cm, A4[1] - 1.4 * cm, A4[0] - 2.2 * cm, A4[1] - 1.4 * cm)
            canvas.restoreState()

    # ── PDF 빌드 ──
    doc.build(story, onFirstPage=draw_cover_page, onLaterPages=add_page_number)
    print(f"PDF 생성 완료: {output_path}")
    return output_path


if __name__ == "__main__":
    build_pdf()
