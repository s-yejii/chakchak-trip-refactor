// 실행: node src/utils/departure.test.mjs (테스트 도구 없이 node 하나로)
import { arrivalGapText, isBoardingPlace } from './departure.js'

const at = (hhmm) => Number(hhmm.slice(0, 2)) * 60 + Number(hhmm.slice(3))
let failed = 0
const checks = [
  ['서울역은 타는 곳', isBoardingPlace('서울역'), true],
  ['문래 골목집은 타는 곳 아님', isBoardingPlace('문래 골목집'), false],
  ['끝 시트 택시', arrivalGapText('서울역', at('18:46'), at('19:00'), '19:00'), 'KTX 19:00 출발 14분 전 도착'],
  ['끝 시트 놓침', arrivalGapText('서울역', at('19:02'), at('19:00'), '19:00'), 'KTX 19:00 출발 2분 뒤 도착 · 놓침'],
  ['끝 시트 회식', arrivalGapText('문래 골목집', at('18:42'), at('18:30'), '18:30'), '목표 18:30보다 12분 늦게 도착'],
  ['끝 시트 이름 없음', arrivalGapText('', at('18:20'), at('18:30'), '18:30'), '목표 18:30보다 10분 일찍 도착'],
]
for (const [name, actual, expected] of checks) {
  if (actual === expected) console.log('통과', name)
  else { failed++; console.log('실패', name, actual, '기대', expected) }
}
process.exit(failed ? 1 : 0)
