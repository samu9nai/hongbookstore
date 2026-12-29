import api from '@/shared/api/client'
import type { ChatReservation } from '../types'

/** 예약 요청 본문. 백엔드 ChatReservationRequest와 같다 */
export interface ReservationPayload {
  meetType: 'on' | 'off'
  placeLabel: string
  reservedAt: string
  oncampusPlaceCode: string | null
  offcampusStationCode: string | null
}

type RoomId = number | string | null

/** 예약이 없으면 서버가 204를 보내고, 이때 null을 돌려준다 */
export const getReservation = async (
  roomId: RoomId
): Promise<ChatReservation | null> =>
  (await api.get<ChatReservation | ''>(`/chat/rooms/${roomId}/reservation`)) ||
  null

export const upsertReservation = (
  roomId: RoomId,
  payload: ReservationPayload
) => api.post<ChatReservation>(`/chat/rooms/${roomId}/reservation`, payload)

export const acceptReservation = (roomId: RoomId, reservationId: number) =>
  api.patch(`/chat/rooms/${roomId}/reservation/${reservationId}/accept`)

export const cancelReservation = (
  roomId: RoomId,
  reservationId: number,
  reason: string
) =>
  api.patch(`/chat/rooms/${roomId}/reservation/${reservationId}/cancel`, {
    reason
  })

export const completeReservation = (roomId: RoomId, reservationId: number) =>
  api.patch(`/chat/rooms/${roomId}/reservation/${reservationId}/complete`)
