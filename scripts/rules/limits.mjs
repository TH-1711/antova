// Nơi duy nhất ghi con số giới hạn. Đếm mọi dòng, kể cả dòng trống và chú thích.
/** Vượt mức này thì cảnh báo, ở mọi file. */
export const MAX = { fileLines: 400, functionLines: 80, complexity: 12 };
/** Mức nên đạt. Chỉ cảnh báo với file là mẫu trong golden ref, vì agent sẽ chép theo. */
export const GOAL = { fileLines: 200, functionLines: 40, complexity: 8 };
