// 여행 끝 시트의 도착 한 줄 (TripEndSheet) — 분 단위 숫자만 다루는 순수 함수라 테스트로 바로 확인할 수 있어요 (utils/departure.test.mjs)

// 기차·버스·비행기 타는 곳인지 (이름이 "역"으로 끝나거나 터미널·공항)
export function isBoardingPlace(name) {
  return /역$|터미널|공항/.test((name || '').trim())
}

// 타는 것 이름: 터미널은 버스, 공항은 비행기, 역은 KTX (11/16 리허설: 동서울터미널인데 "KTX"로 나오던 문제)
export function rideNameFor(placeName) {
  const name = placeName || ''
  if (/터미널/.test(name)) return '버스'
  if (/공항/.test(name)) return '비행기'
  return 'KTX'
}

// 여행 끝 시트 한 줄: 타는 곳이면 출발 시각 기준, 그 밖은 목표 시각 기준
export function arrivalGapText(placeName, arrivedMin, plannedMin, plannedText) {
  const gap = arrivedMin - plannedMin
  if (isBoardingPlace(placeName)) {
    const ride = rideNameFor(placeName)
    if (gap > 0) return ride + ' ' + plannedText + ' 출발 ' + gap + '분 뒤 도착 · 놓침'
    return ride + ' ' + plannedText + ' 출발 ' + -gap + '분 전 도착'
  }
  if (gap > 0) return '목표 ' + plannedText + '보다 ' + gap + '분 늦게 도착'
  if (gap < 0) return '목표 ' + plannedText + '보다 ' + -gap + '분 일찍 도착'
  return '목표 ' + plannedText + ' 딱 맞게 도착'
}
