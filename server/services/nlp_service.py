"""
NLP 서비스
- 사투리 변환, 의도 파악, 유사어 매칭을 담당
- 모든 매핑 데이터는 JSON 파일에서 로드 (하드코딩 X)
"""
import json
from pathlib import Path

# 데이터 파일 경로 — server/data/ 디렉토리 기준
DATA_DIR = Path(__file__).parent.parent / "data"


class NlpService:
    """
    자연어 처리 서비스
    - convert_dialect(): 사투리 → 표준어 변환
    - classify_intent(): 질문 의도 분류 (Task 4에서 추가)
    - match_synonym(): 유사어 → 표준 지명 매칭 (Task 5에서 추가)
    """

    def __init__(self):
        # JSON 파일에서 매핑 데이터 로드
        self._dialect_map = self._load_json("dialect_map.json")

    def _load_json(self, filename: str) -> dict:
        """JSON 데이터 파일 로드 — 파일 없으면 빈 dict 반환"""
        path = DATA_DIR / filename
        if not path.exists():
            return {}
        with open(path, "r", encoding="utf-8") as f:
            return json.load(f)

    def convert_dialect(self, text: str) -> str:
        """
        부산 사투리를 표준어로 변환
        - dialect_map.json의 매핑을 기반으로 치환
        - 긴 키워드부터 먼저 치환 (부분 매칭 충돌 방지)
        """
        if not text:
            return ""

        # 긴 사투리부터 먼저 치환 (예: "있나예"를 "있나" + "예"로 쪼개지 않도록)
        sorted_dialects = sorted(
            self._dialect_map.keys(),
            key=len,
            reverse=True,
        )

        result = text
        for dialect in sorted_dialects:
            standard = self._dialect_map[dialect]
            result = result.replace(dialect, standard)

        return result
