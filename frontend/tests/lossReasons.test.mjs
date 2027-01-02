// Rút kinh nghiệm từ ca trượt (lib/lossReasons.ts).
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  choiceLabel, isRecorded, lossTitle, lostChoices, matchLevel, matchRows, TITLE_LENGTH,
} from '../src/lib/lossReasons.ts';
import { isUsable } from '../src/lib/requirementRules.ts';

const requirement = (id, name = id, page = 1) => ({ id, name, page, condition: 'x', confirmed: true });
const result = (requirement_id, status) => ({ requirement_id, status, reason: `lý do ${requirement_id}` });
const row = (id, status) => ({ requirement: requirement(id), result: status ? result(id, status) : null });
const match = (id, matchedBy, ...requirementIds) => ({ lossCase: { id }, matchedBy, requirementIds });

test('lostChoices: yêu cầu chấm chưa đạt đứng đầu, chưa chấm đứng trước yêu cầu đã đạt', () => {
  const list = ['dat', 'moi', 'ro', 'truot'].map((id) => requirement(id));
  const choices = lostChoices(list, [result('dat', 'dat'), result('ro', 'chua_ro'), result('truot', 'khong_dat')]);
  assert.deepEqual(choices.map((c) => c.requirement.id), ['truot', 'ro', 'moi', 'dat']);
  assert.equal(choices[0].reason, 'lý do truot');
  assert.equal(choices[2].reason, '');
});

test('choiceLabel: hai yêu cầu trùng tên vẫn phân biệt được nhờ số trang', () => {
  const both = [requirement('a', 'Hợp đồng', 22), requirement('b', 'Hợp đồng', 23)];
  const [a, b] = lostChoices(both, [result('a', 'khong_dat')]);
  assert.equal(choiceLabel(a), 'Hợp đồng (chấm chưa đạt, trang 22)');
  assert.equal(choiceLabel(b), 'Hợp đồng (trang 23)');
});

test('isRecorded: cùng tên cùng trang mà khác câu trích là hai yêu cầu', () => {
  const [choice] = lostChoices([{ ...requirement('a', 'Nhân sự', 30), quote: 'Trưởng nhóm' }], []);
  const recorded = (name, page, quote) => [{ requirement: { name, page, quote } }];
  assert.equal(isRecorded(choice, recorded('Nhân sự', 30, 'Trưởng nhóm')), true);
  assert.equal(isRecorded(choice, recorded('Nhân sự', 30, 'Kỹ sư')), false);
  assert.equal(isRecorded(choice, recorded('Nhân sự', 31, 'Trưởng nhóm')), false);
  assert.equal(isRecorded(choice, [{ requirement: null }]), false);
});

test('isUsable: yêu cầu trượt cổng chỉ dùng được khi đã sửa điều kiện và xác nhận', () => {
  const failed = { guardPassed: false, confirmed: true, edited: true, condition: 'Từ 5 năm', originalCondition: 'Từ 3 năm' };
  assert.equal(isUsable({ guardPassed: true, confirmed: false }), true);
  assert.equal(isUsable(failed), true);
  assert.equal(isUsable({ ...failed, confirmed: false }), false);
  assert.equal(isUsable({ ...failed, originalCondition: ' Từ 5 năm ' }), false);
});

test('lossTitle: tên gói dài bị cắt, tên yêu cầu còn đủ, không vượt giới hạn của backend', () => {
  assert.equal(lossTitle('Gói A', 'Hợp đồng tương tự'), 'Gói A: Hợp đồng tương tự');
  const long = lossTitle('g'.repeat(400), 'Hợp đồng tương tự');
  assert.equal(long.length, TITLE_LENGTH);
  assert.ok(long.endsWith('…: Hợp đồng tương tự'));
  assert.ok(lossTitle('g'.repeat(400), 'y'.repeat(300)).length <= TITLE_LENGTH);
});

test('matchLevel: chỉ ca cùng chỉ số mới báo mạnh', () => {
  assert.equal(matchLevel('METRIC', 'khong_dat'), 'REPEATING');
  assert.equal(matchLevel('METRIC', 'chua_ro'), 'ASK');
  assert.equal(matchLevel('METRIC', null), 'ASK');
  assert.equal(matchLevel('METRIC', 'dat'), 'REMIND');
  assert.equal(matchLevel('GROUP', 'khong_dat'), 'REMIND');
});

test('matchRows: ca khớp nhiều yêu cầu thì lấy yêu cầu đáng lo nhất, đáng lo nhất đứng đầu', () => {
  const rows = [row('ok', 'dat'), row('bad', 'khong_dat'), row('new', null)];
  const matches = [match('nhom', 'GROUP', 'bad'), match('hoi', 'METRIC', 'new'), match('lap', 'METRIC', 'ok', 'bad')];
  assert.deepEqual(matchRows(matches, rows).map((m) => [m.match.lossCase.id, m.level, m.row.requirement.id]), [
    ['lap', 'REPEATING', 'bad'], ['hoi', 'ASK', 'new'], ['nhom', 'REMIND', 'bad'],
  ]);
});

test('matchRows: bỏ ca chỉ vào yêu cầu không còn trên màn hình', () => {
  assert.deepEqual(matchRows([match('cu', 'METRIC', 'da-trich-lai')], [row('ok', 'dat')]), []);
});
