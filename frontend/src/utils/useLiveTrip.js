// 여행 중 화면 공통 동작 (④). "use…" 함수: 여러 화면이 같은 상태·동작을 같이 쓰게 묶은 함수(Vue composable)
//   - 진행 중인 여행을 찾고
//   - 브라우저 GPS가 바뀔 때마다 POST /live/track (같은 점을 너무 자주 보내지 않게 간격을 둠)
//   - 30초마다 POST /live/status로 지금 상황을 다시 계산
//     (11/04: GPS가 바뀔 때마다 다시 계산하던 걸, 위치를 저장할 때(20초 간격)만 같이 하게 바꿈.
//      휴대폰 GPS는 거의 1초마다 와서 매번 서버 계산·길찾기 API·지도 다시 그리기가 돌았어요)
// 화면을 떠날 때 stop()을 꼭 불러야 타이머·GPS 감시가 꺼져요.
import { ref } from 'vue'
import { getLiveStatus, getTrip, getTripList, sendTrack } from '@/api/trips'
import { useTripStore } from '@/stores/trip'

const STATUS_INTERVAL_MS = 30000 // 30초마다 요청
const TRACK_MIN_GAP_MS = 20000 // GPS 저장 최소 간격

export function useLiveTrip() {
  const store = useTripStore()
  const tripId = ref(null)
  const status = ref(null) // live/status 응답
  const trip = ref(null) // 여행 전체 (칸 state·arrivedAt·departedAt을 씀)
  const position = ref(null) // { lat, lng }
  const error = ref('')
  // 화면 상태: loading 여행 찾는 중 / none 진행 중인 여행 없음 / gps 위치 기다리는 중 / gps-error 위치 못 받음 / ready
  const phase = ref('loading')
  const gpsError = ref('')
  let watchId = null
  let statusTimer = null
  let lastTrackAt = 0

  // 진행 중인 여행이 있으면 시작 (없으면 phase가 none)
  async function start() {
    phase.value = 'loading'
    const id = await findOngoingTripId()
    if (!id) {
      phase.value = 'none'
      return false
    }
    tripId.value = id
    store.tripId = id
    phase.value = 'gps'
    watchGps()
    statusTimer = setInterval(refresh, STATUS_INTERVAL_MS)
    return true
  }

  function stop() {
    if (watchId !== null && navigator.geolocation) navigator.geolocation.clearWatch(watchId)
    clearInterval(statusTimer)
    watchId = null
  }

  // 상태가 ongoing인 여행만 (오늘 날짜인 planned 여행은 아직 시작 전이라 여행 중 화면에 오지 않음)
  async function findOngoingTripId() {
    try {
      const trips = await getTripList()
      const ongoing = trips.find((item) => item.status === 'ongoing')
      return ongoing ? ongoing.id : null
    } catch (e) {
      error.value = e.message
      return null
    }
  }

  // 지금 상황 다시 계산 + 여행(칸 기록) 다시 받기
  async function refresh() {
    if (!tripId.value || !position.value) return
    try {
      const [nextStatus, nextTrip] = await Promise.all([ // Promise.all: 두 요청을 같이 보내고 둘 다 올 때까지 기다림
        getLiveStatus(tripId.value, position.value.lat, position.value.lng), // api/trips.js: POST /live/status
        getTrip(tripId.value),
      ])
      status.value = nextStatus
      trip.value = nextTrip
      error.value = ''
      phase.value = 'ready'
    } catch (e) {
      error.value = e.message
      if (e.status === 400 || e.status === 404) phase.value = 'none' // 여행 종료나 삭제 등 여행중 아닐때 에러처리
    }
  }

  // 위치가 바뀌면: 지도 위 내 위치는 바로, 저장 + 상황 다시 계산은 간격(20초)을 두고
  async function moveTo(lat, lng, accuracy = null) {
    position.value = { lat, lng }
    store.position = position.value // 대안 화면도 같은 위치를 씀
    const now = Date.now()
    if (now - lastTrackAt >= TRACK_MIN_GAP_MS) {
      lastTrackAt = now
      try {
        await sendTrack(tripId.value, lat, lng, accuracy)
      } catch (e) {
        error.value = e.message
      }
      await refresh() // 저장한 뒤(도착·출발 기록이 바뀌었을 수 있음) 상황 다시 계산
      return
    }
    if (!status.value) await refresh() // 아직 상황을 한 번도 못 받았으면 바로
  }

  // 진짜 GPS: watchPosition은 위치가 바뀔 때마다 알려 줌
  function watchGps() {
    if (!navigator.geolocation) {
      gpsError.value = '이 브라우저는 위치를 지원하지 않아요'
      phase.value = 'gps-error'
      return
    }
    watchId = navigator.geolocation.watchPosition(
      (pos) => {
        gpsError.value = ''
        moveTo(pos.coords.latitude, pos.coords.longitude, pos.coords.accuracy)
      },
      (e) => {
        gpsError.value = e.code === 1 ? '위치 권한이 꺼져 있어요. 브라우저 주소창 옆 자물쇠에서 위치를 허용해 주세요.' : '지금 위치를 받지 못했어요. 잠시 뒤 다시 시도해 주세요.'
        if (!position.value) phase.value = 'gps-error' // 이미 위치가 있으면 마지막 위치로 계속 보여 줌
      },
      { enableHighAccuracy: true, maximumAge: 10000, timeout: 20000 },
    )
  }

  // GPS 다시 시도
  function retryGps() {
    stop()
    phase.value = 'gps'
    watchGps()
    statusTimer = setInterval(refresh, STATUS_INTERVAL_MS)
  }

  return { tripId, status, trip, position, error, phase, gpsError, start, stop, refresh, retryGps }
}
