import { bidApi, type Bid } from '@/lib/bids';
import { noGoApi } from '@/lib/matching';

/** GO: tham gia thầu. Gói chưa theo thì tạo trước, rồi chuyển sang đang soạn. */
export async function decideGo(tenderId: string, bid?: Bid) {
  const saved = bid ?? (await bidApi.create(tenderId));
  await bidApi.move(saved.id, 'PREPARING');
  return saved.id;
}

/** NO GO: bỏ khỏi danh sách quan tâm rồi đưa gói sang nhóm bị loại. Xóa không được thì chưa ghi NO GO. */
export async function decideNoGo(tenderId: string, bid?: Bid) {
  if (bid) await bidApi.remove(bid.id);
  await noGoApi.set(tenderId, true);
}
