# Tình huống kiểm thử cho đội agent soạn hồ sơ

Danh sách các tình huống khó mà người dùng có thể gặp, và kết quả thử trên mã ngày 31/12/2026, sau khi đã sửa các lỗi của ba vòng thử. Người viết test không phải người viết mã, và không sửa mã.

Có 146 tình huống: 127 đạt, 0 hỏng, 19 chưa thử.

## Cách đọc

Bốn ý chính cần giữ:

1. **Tắt đột ngột** vẫn chạy tiếp, không mất việc đã xong.
2. **Chạy lại đúng**, không soạn hai lần, không tốn tiền hai lần.
3. **Hỏi và nghe người dùng** đúng cách.
4. **Biết điểm dừng**.

| Kết quả | Nghĩa |
|---|---|
| Đạt | Đã thử, chạy đúng |
| **Hỏng** | Đã thử, phần mềm chạy sai |
| Chưa thử | Chưa có test, lý do ghi ở cột cuối |

Mức nặng: **Rất nặng** là hồ sơ có thể sai hoặc lộ giá mà không ai biết. **Nặng** là kẹt việc hoặc mất tiền. **Vừa** là gây bực, làm lại được. **Nhẹ** là hiếm gặp.

Test nằm ở `ai-service/tests/scenarios/`. Mỗi bảng ghi tên file, cột "Test" ghi tên hàm, bỏ chữ `test_` ở đầu.

## Việc cần sửa trước

Không còn lỗi nào đang mở: 25 lỗi của ba vòng đã sửa xong. Còn lại là các dòng "Chưa thử" và các câu hỏi ở cuối trang.

## Thử lại chính bộ test

Test đạt hết chưa chắc đã tốt. Vì vậy mã được cố ý làm hỏng 32 kiểu, mỗi lần một kiểu, ví dụ bỏ điều kiện "phải có người duyệt" hoặc cho duyệt bản có giá. Test báo hỏng ở cả 32 kiểu. Lần đầu có ba kiểu lọt, sau đó đã thêm test. Riêng quy tắc đóng thầu, mã được làm hỏng thêm 14 kiểu, rồi 8 kiểu nữa sau khi sửa lỗi. Test báo hỏng ở cả 22 kiểu.

## Ý 1. Tắt đột ngột

Các test này tắt hẳn tiến trình thật hoặc cắt kết nối database thật, không giả vờ. T01 tới T04, T12, T13 và L01 thử tắt ở **mọi** lần lưu và mọi lần gọi AI. File `test_crash_at_every_save.py` (T01 tới T04, T12, T13), `test_crash_whole_team.py` (T05 tới T07), `test_database_outage.py` (T08 tới T10), `test_run_again.py` (T11), `test_long_outage.py` (T19, T20), `test_outcome_saved.py` (T21, T22), `test_work_lost.py` (T24 tới T27). T23 ở `test_crash_at_every_save.py`.

T19 và T20 cắt đường mạng thật tới database trong bốn giây, và hạ mức chờ kết nối từ 10 giây xuống 1 giây để không phải đợi lâu. T21 và T22 chỉ giả lỗi lúc lưu kết quả.

| Mã | Tình huống người dùng gặp | Ý chính | Mức nặng | Test | Kết quả |
|---|---|---|---|---|---|
| T01 | Mất điện ở bất kỳ lúc nào, bật lại rồi làm nốt tới khi duyệt | 1 | Nặng | `every_task_can_still_be_brought_to_the_end` | Đạt |
| T02 | Mất điện đúng lúc đang lưu, bật lại thì mục đã "duyệt" dù chưa ai bấm | 1, 4 | Rất nặng | `a_crash_never_approves_a_draft` | Đạt |
| T03 | Đã được báo "đã nhận" rồi mất điện: lượt soạn, ghi chú, câu trả lời, lệnh duyệt phải còn | 1, 3 | Rất nặng | `confirmed_work_is_never_lost` | Đạt |
| T04 | Bản nháp cuối phải giống như chưa từng mất điện | 1, 2 | Rất nặng | `final_draft_is_the_same_as_without_a_crash` | Đạt |
| T05 | Bốn agent ở bốn trạng thái: chờ người, lỗi, đang gọi AI, đã duyệt. Mất điện rồi bật lại | 1, 2 | Nặng | `four_agents_in_four_states_come_back_as_they_were` | Đạt |
| T06 | Mất điện ba lần liền ở cùng một lượt gọi AI | 1, 2 | Nặng | `three_power_cuts_in_a_row_during_the_same_model_call` | Đạt |
| T07 | Đóng máy khi còn câu hỏi, đêm máy chủ khởi động lại, sáng hôm sau trả lời. Thử cả tắt ngang và tắt bình thường | 1, 3 | Nặng | `real_server_keeps_the_run_and_its_question` | Đạt |
| T08 | Database ngắt vài giây khi AI đang soạn hoặc đang soi | 1 | Nặng | `agent_does_not_hang_after_a_short_outage` | Đạt |
| T09 | Database ngắt đúng lúc gửi trả lời, người dùng bấm gửi lại | 1, 3 | Nặng | `reply_during_an_outage_can_be_sent_again` | Đạt |
| T10 | Mở trang ngay sau khi database chạy lại | 1 | Vừa | `draft_can_be_read_right_after_an_outage` | Đạt |
| T11 | Mất dữ liệu đã lưu của một agent, ba agent kia còn nguyên | 1 | Vừa | `one_lost_section_does_not_hide_the_other_three` | Đạt |
| T12 | Mất điện trong lúc đang "Chạy lại" một mục lỗi | 1, 2 | Nặng | Sáu test của `test_crash_at_every_save.py`, nhánh `retry` | Đạt |
| T13 | Mất điện trước khi lượt soạn được lưu: không được tốn tiền | 1, 2 | Vừa | `nothing_is_spent_when_the_start_was_not_saved` | Đạt |
| T14 | Một bước lần nào chạy cũng làm sập dịch vụ, bật lại lại sập | 1, 4 | Nặng | | Chưa thử: chưa có quy tắc sau mấy lần thì thôi |
| T15 | Mất điện ngay sau khi bấm bắt đầu, trang chưa nhận được mã lượt soạn | 1, 2 | Nặng | | Chưa thử: chưa có API tìm lượt soạn theo gói thầu |
| T16 | Database chưa bật khi dịch vụ AI khởi động | 1 | Vừa | | Chưa thử: đọc mã thì cả dịch vụ không lên, kể cả phần không cần database. Cần chốt có chấp nhận không |
| T17 | Cập nhật phần mềm, bản cũ và bản mới cùng chạy một lúc | 1, 2 | Nặng | | Chưa thử: tài liệu bàn giao đã cấm chạy hai bản |
| T18 | Máy chủ chỉ cho 10 tới 30 giây để tắt, trong khi một lượt gọi AI có thể tới 55 giây | 1, 2 | Nhẹ | | Chưa thử: tùy cách triển khai. Hậu quả giống T01, mất một lượt gọi |
| T19 | Database mất hẳn vài giây, lâu hơn mức chờ kết nối: một mục đang soạn, một mục vừa lỗi, một mục chờ người. Sau đó cả ba đều đi tiếp được | 1, 2 | Nặng | `everybody_can_go_on_after_a_long_outage` | Đạt |
| T20 | Khởi động lại dịch vụ ngay trong lúc database đang mất | 1 | Nặng | `service_can_be_stopped_during_an_outage` | Đạt |
| T21 | AI đã làm xong nhưng database từ chối lưu kết quả năm lần liền: lưu lại cho tới khi được, không gọi AI lần nữa | 1, 2 | Nặng | `outcome_is_offered_until_the_database_takes_it` | Đạt |
| T22 | Đang chờ lưu lại mà tắt dịch vụ: phải tắt được, bật lại không tốn tiền soạn lần nữa | 1, 2 | Nặng | `waiting_for_the_database_does_not_block_a_stop` | Đạt |
| T23 | Mất điện không được làm bỏ qua bước soi | 1, 4 | Rất nặng | `a_crash_never_skips_a_step` | Đạt |
| T24 | Mất dữ liệu của một mục: mục đó báo rõ lý do, ba mục kia vẫn duyệt và trả lại được | 1, 3 | Nặng | `lost_section_is_named_and_the_others_go_on` | Đạt |
| T25 | Bấm nút ở mục đã mất dữ liệu: phải báo đúng lý do, kể cả khi bấm "Chạy lại" | 1, 3 | Vừa | `reply_to_a_lost_section_says_what_happened` | Đạt |
| T26 | Soạn lại mục đã mất dữ liệu bằng một lượt mới | 1, 2 | Nặng | `lost_section_can_be_written_in_a_new_run` | Đạt |
| T27 | Mất dữ liệu của một mục đang soạn dở: dịch vụ vẫn bật lên được, mục còn lại chạy tiếp | 1 | Nặng | `work_lost_while_it_was_running_does_not_stop_the_restart` | Đạt |
| T28 | Cập nhật bản có giờ đóng thầu trên database đã có lượt soạn của bản cũ | 1 | Nặng | | Chưa thử: cần một database riêng. Đọc mã thì bảng cũ không được thêm cột giờ đóng thầu, nên dịch vụ không lên. Cần chốt có dữ liệu cũ phải giữ không |

## Ý 2. Chạy lại đúng

File `test_run_again.py` (L03 tới L10), `test_retry.py` (L11 tới L20, L24 tới L26), L01 ở `test_crash_at_every_save.py`, L02 ở `test_stopping.py`.

| Mã | Tình huống người dùng gặp | Ý chính | Mức nặng | Test | Kết quả |
|---|---|---|---|---|---|
| L01 | Mỗi lần mất điện chỉ được tốn thêm nhiều nhất một lượt gọi AI | 2 | Nặng | `a_crash_costs_at_most_the_call_in_flight` | Đạt |
| L02 | Mất điện giữa các vòng sửa, bật lại không được đếm lại từ đầu | 2, 4 | Nặng | `power_cut_does_not_start_the_count_again` | Đạt |
| L03 | Bấm "Bắt đầu" sáu lần liền | 2 | Nặng | `double_click_on_start_makes_one_run` | Đạt |
| L04 | Mục pháp chế đang soạn, người khác bấm soạn pháp chế và nhân sự | 2 | Vừa | `start_that_overlaps_is_refused_as_a_whole` | Đạt |
| L05 | Chọn trùng một agent hai lần | 2 | Nhẹ | `same_agent_named_twice_works_once` | Đạt |
| L06 | Mọi mục đang chờ người hoặc đã duyệt, khởi động lại ba lần | 2 | Nặng | `restart_costs_nothing_when_nothing_is_open` | Đạt |
| L07 | Một lượt bị lỗi, bấm soạn lượt mới | 2 | Vừa | `new_run_can_start_after_a_failure` | Đạt |
| L08 | Gõ nhầm giá vào dặn dò, bị từ chối, sửa rồi gửi lại | 2, 3 | Vừa | `refused_start_can_be_corrected_and_sent_again` | Đạt |
| L09 | Ba công ty cùng bắt đầu, 12 mục một lúc, không lẫn dữ liệu | 2, 3 | Rất nặng | `twelve_sections_at_once_all_finish_with_their_own_data` | Đạt |
| L10 | Bản nháp chờ ba tuần, chứng chỉ hết hạn trong lúc đó, người dùng trả lại bản nháp | 2, 3 | Nặng | `document_that_expired_while_the_draft_waited_is_noticed` | Đạt |
| L11 | AI lỗi giữa chừng, bấm "Chạy lại": đi tiếp từ bước lỗi, không làm lại bước đã xong | 2 | Nặng | `retry_goes_on_from_the_failed_step` | Đạt |
| L12 | Lỗi khi đang viết lại theo ghi chú, "Chạy lại" vẫn nhớ ghi chú | 2, 3 | Nặng | `retry_after_a_returned_draft_uses_the_version_on_the_screen` | Đạt |
| L13 | "Chạy lại" một mục, ba mục kia không đổi | 2 | Vừa | `retry_leaves_the_other_agents_alone` | Đạt |
| L14 | Bấm "Chạy lại" sáu lần liền | 2 | Nặng | `double_click_on_retry_runs_once` | Đạt |
| L15 | Bấm "Chạy lại" ở mục không lỗi | 2 | Vừa | `retry_is_only_for_failed_tasks` | Đạt |
| L16 | Duyệt, trả lại hoặc trả lời ở mục đang lỗi | 2, 4 | Nặng | `failed_task_takes_no_other_reply` | Đạt |
| L17 | "Chạy lại" vẫn lỗi, bấm lần nữa | 2 | Vừa | `retry_may_fail_again_and_be_tried_again` | Đạt |
| L18 | Mục lỗi, dịch vụ khởi động lại: không tự chạy, chờ người bấm | 2, 4 | Nặng | `failed_task_waits_for_the_user_after_a_restart` | Đạt |
| L19 | Lượt tạo ở chế độ dữ liệu mẫu, dịch vụ nay chạy AI thật | 2 | Nặng | `retry_in_another_ai_mode_is_refused` | Đạt |
| L20 | Đã mở lượt mới đang soạn, quay lại "Chạy lại" lượt cũ | 2 | Vừa | `retry_waits_for_a_newer_run_of_the_same_section` | Đạt |
| L21 | Thêm hợp đồng vào kho năng lực sau khi đã bắt đầu soạn | 2, 3 | Vừa | | Chưa thử: chưa có quy tắc. Hiện agent dùng dữ liệu lúc bắt đầu |
| L22 | Hai lượt soạn cùng một mục, cùng chờ duyệt, rồi cả hai được duyệt | 2, 3 | Nặng | | Chưa thử: chưa có quy tắc bản nào vào hồ sơ |
| L23 | Cập nhật phần mềm trong lúc có bản nháp đang chờ | 1, 2 | Vừa | | Chưa thử: chưa có phiên bản thứ hai của dữ liệu để thử |
| L24 | "Chạy lại" không mở thêm số lần sửa | 2, 4 | Nặng | `retry_does_not_open_a_new_budget` | Đạt |
| L25 | Bật nhầm chế độ AI làm mục báo lỗi, bật lại đúng chế độ thì "Chạy lại" được | 1, 2 | Vừa | `run_marked_by_a_mode_change_can_go_on_in_its_own_mode` | Đạt |
| L26 | Màn hình cũ bấm "Chạy lại" bản đã bị thay | 2, 3 | Vừa | `old_screen_cannot_retry` | Đạt |

## Ý 3. Hỏi và nghe người dùng

File `test_user_replies.py` (N01 tới N11), `test_questions.py` (N12 tới N21), `test_approval_rules.py` (N22 tới N30), `test_answers_kept.py` (N36 tới N40), `test_price_words.py` (N41 tới N44).

| Mã | Tình huống người dùng gặp | Ý chính | Mức nặng | Test | Kết quả |
|---|---|---|---|---|---|
| N01 | Hai đồng nghiệp cùng lúc: một người duyệt, một người trả lại | 3 | Nặng | `two_colleagues_approve_and_return_at_the_same_moment` | Đạt |
| N02 | Màn hình cũ, bấm duyệt bản đã bị thay | 3 | Rất nặng | `old_screen_cannot_approve_the_new_draft` | Đạt |
| N03 | Mở trang khi AI còn đang sửa, một giờ sau bấm duyệt "phiên bản 1". Chữ đã đổi, số phiên bản thì không | 3 | Rất nặng | `one_version_number_stands_for_one_text` | Đạt |
| N04 | Mở trang đúng lúc đồng nghiệp trả lại: thấy số phiên bản mới, chữ cũ, và nút duyệt | 3 | Vừa | `page_opened_during_a_colleagues_return_is_not_a_mix` | Đạt |
| N05 | Trả lại một mục, ba mục kia không đổi | 3 | Nặng | `returning_one_section_leaves_the_others_alone` | Đạt |
| N06 | Duyệt mục đã xong trong khi mục khác còn đang soạn | 3 | Vừa | `finished_section_can_be_approved_while_another_is_written` | Đạt |
| N07 | Bấm tiếp vào mục đã duyệt | 3, 4 | Nặng | `approved_section_is_closed` | Đạt |
| N08 | Trả lại lần hai với ghi chú khác | 3 | Vừa | `second_return_follows_the_newest_note` | Đạt |
| N09 | Gửi lệnh lạ, ghi chú trống, ghi chú quá dài, số phiên bản vô lý | 3 | Vừa | `nonsense_is_refused_and_changes_nothing` | Đạt |
| N10 | Công ty khác mở hoặc duyệt lượt soạn của mình | 3 | Rất nặng | `unknown_run_and_agent_are_not_found` | Đạt |
| N11 | Dán chữ từ PDF hỏng, có ký tự ẩn mà database không lưu được | 3 | Vừa | `text_copied_from_a_broken_pdf_is_never_a_server_error` | Đạt |
| N12 | AI hỏi doanh thu, người dùng trả lời "7". AI không được cho biết "7" là trả lời câu nào | 3 | Nặng | `writer_learns_which_question_was_answered` | Đạt |
| N13 | AI hỏi cả doanh thu và hợp đồng, người dùng trả lời cả hai. AI vẫn bị báo là thiếu hợp đồng | 3 | Vừa | `one_reply_answers_questions_of_both_kinds` | Đạt |
| N14 | Trả lời vô ích: "Không biết", "?" | 3, 4 | Vừa | `useless_answer_ends_in_a_draft_and_not_in_another_question` | Đạt |
| N15 | Trả lời bằng con số, bản nháp được dùng số đó | 3 | Nặng | `number_from_the_answer_may_be_used_in_the_draft` | Đạt |
| N16 | Duyệt khi còn câu hỏi | 3, 4 | Nặng | `section_with_open_questions_cannot_be_approved` | Đạt |
| N17 | Trả lời cùng một câu hỏi hai lần | 2, 3 | Vừa | `second_answer_to_the_same_question_is_refused` | Đạt |
| N18 | Lỡ gõ giá dự thầu vào câu trả lời hoặc ghi chú. "Giá dự thầu" và "chào thầu" bị chặn, "bỏ thầu" thì lọt | 3 | Rất nặng | `bid_price_in_a_reply_never_reaches_the_model` | Đạt |
| N19 | AI hỏi giá bằng từ khác: "chào thầu bao nhiêu tiền?", "chào giá", "giảm giá". Câu hỏi vẫn hiện cho người dùng | 3 | Rất nặng | `agent_never_asks_for_the_bid_price` | Đạt |
| N20 | Hồ sơ lớn sát mức cho phép, AI hỏi, nhưng trả lời gì cũng bị báo quá dài | 3, 4 | Vừa | `question_can_still_be_answered_when_the_bid_is_as_big_as_allowed` | Đạt |
| N21 | Không trả lời câu hỏi mà trả lại bản nháp | 3 | Vừa | `returning_instead_of_answering_is_possible` | Đạt |
| N22 | Duyệt bản nháp có giá dự thầu: luôn bị chặn | 3, 4 | Rất nặng | `draft_with_a_bid_price_is_never_approved` | Đạt |
| N23 | Vừa có giá vừa có lỗi khác, người dùng chấp nhận lỗi: vẫn bị chặn vì giá | 3, 4 | Rất nặng | `price_wins_over_accepted_problems` | Đạt |
| N24 | Trả lại, bản mới sạch giá thì duyệt được | 3 | Nặng | `approval_works_again_once_the_price_is_gone` | Đạt |
| N25 | Trả lại mà giá vẫn còn | 3, 4 | Rất nặng | `price_that_stays_after_a_return_is_still_refused` | Đạt |
| N26 | Khởi động lại rồi mới bấm duyệt bản có giá | 1, 3 | Rất nặng | `price_is_still_refused_after_a_restart` | Đạt |
| N27 | Bản nháp có số bịa: chỉ duyệt được khi người dùng nói rõ là chấp nhận | 3, 4 | Rất nặng | `blocking_problem_needs_an_explicit_yes` | Đạt |
| N28 | Người soi nêu lỗi nặng: cũng phải nói rõ là chấp nhận | 3, 4 | Nặng | `reviewer_blocker_also_needs_an_explicit_yes` | Đạt |
| N29 | Chấp nhận lỗi của bản cũ không được tính cho bản mới | 3 | Nặng | `yes_for_one_draft_does_not_count_for_the_next` | Đạt |
| N30 | Chỉ còn gợi ý, không có lỗi nặng: duyệt bình thường | 3 | Vừa | `suggestions_do_not_stand_in_the_way` | Đạt |
| N31 | Trả lời "1,85 tỷ" trống không, không có chữ "giá dự thầu" | 3 | Rất nặng | | Chưa thử: con số trần không có dấu hiệu để nhận ra. Chặn từ câu hỏi (N19) là chính |
| N32 | Trả lời "công ty không có": hiện được lưu như một dữ liệu của công ty | 3 | Vừa | | Chưa thử: chưa có cách trả lời "không có" riêng |
| N33 | Cần biết ai đã duyệt | 3 | Vừa | | Chưa thử: API chưa nhận tên người bấm |
| N34 | Duyệt nhầm, muốn mở lại | 3 | Vừa | | Chưa thử: chưa có quy tắc |
| N35 | Người soi nêu lỗi nặng nhưng ghi sai số trang: lỗi bị bỏ, người dùng không thấy | 3, 4 | Nặng | | Chưa thử: tài liệu API đang quy định bỏ. Nên xem lại |
| N36 | Trả lời xong thì AI lỗi, bấm "Chạy lại": câu trả lời còn và chỉ được dùng một lần | 2, 3 | Nặng | `answer_survives_a_failure_and_a_retry` | Đạt |
| N37 | Lần gọi AI đầu tiên lỗi, "Chạy lại" rồi AI mới hỏi | 2, 3 | Vừa | `question_can_come_after_a_retry` | Đạt |
| N38 | Trả lời ở bản 1, trả lại hai lần: AI vẫn nhớ câu hỏi và câu trả lời | 3 | Nặng | `question_and_answer_are_still_known_two_versions_later` | Đạt |
| N39 | Người dùng trả lời "Có": người soi phải thấy cả câu hỏi. Chưa thử với AI thật | 3 | Vừa | `reviewer_also_learns_which_question_was_answered` | Đạt |
| N40 | Mở trang khi AI đang viết lại: không hiện chữ, lỗi hay câu hỏi của bản cũ | 3 | Vừa | `nothing_unfinished_is_shown_while_the_agent_works` | Đạt |
| N41 | Dán giá dự thầu từ Word hoặc trang web, có ký tự ẩn hoặc dòng trống ở giữa | 3 | Rất nặng | `price_pasted_from_another_program_is_found` | Đạt |
| N42 | AI hỏi "Công ty đã tham gia dự thầu gói nào tương tự?": câu hỏi phải tới người dùng | 3 | Nặng | `honest_question_reaches_the_user` | Đạt |
| N43 | Kho năng lực ghi "đã tham gia dự thầu", "hóa đơn giá trị gia tăng" kèm số tiền: vẫn phải soạn được | 3, 4 | Nặng | `honest_company_data_does_not_stop_the_team` | Đạt |
| N44 | Thư ghi "tham gia dự thầu gói thầu số" kèm số thông báo kiểu cũ, chỉ có chữ số: vẫn phải duyệt được | 3, 4 | Nặng | `cover_letter_with_an_old_style_tender_number_can_be_approved` | Đạt |

## Ý 4. Biết điểm dừng

File `test_stopping.py` (D01 tới D05, D07 tới D09, D27, D28), `test_questions.py` (D06), `test_bad_model_replies.py` (D10 tới D16, D23, D24, D26), `test_answers_kept.py` (D25), `test_bid_closed.py` (D17, D29 tới D33), `test_bid_closes_while_working.py` (D34 tới D38, D46 tới D48), `test_bid_extended.py` (D39 tới D45).

| Mã | Tình huống người dùng gặp | Ý chính | Mức nặng | Test | Kết quả |
|---|---|---|---|---|---|
| D01 | Người soi không bao giờ hài lòng: dừng sau hai lần sửa, đưa cho người | 4 | Nặng | `reviewer_who_is_never_happy_stops_after_two_fixes` | Đạt |
| D02 | Lần sửa cuối cùng mới đạt: lỗi cũ không còn hiện | 4 | Vừa | `problem_solved_by_the_very_last_fix_is_not_shown_any_more` | Đạt |
| D03 | AI quên một yêu cầu: dừng, không tốn tiền gọi người soi | 4 | Vừa | `forgotten_requirement_stops_without_paying_the_reviewer` | Đạt |
| D04 | Người dùng bảo ghi "37 kỹ sư" nhưng không có dữ liệu nào nói vậy | 3, 4 | Nặng | `instruction_with_a_number_nobody_can_prove_ends_with_the_user` | Đạt |
| D05 | Trả lại năm lần liền: mỗi lần tốn đúng một mức giới hạn | 4 | Nặng | `every_return_has_its_own_limit` | Đạt |
| D06 | Trả lời câu hỏi không làm giới hạn đếm lại | 4 | Vừa | `answer_does_not_reset_the_limit` | Đạt |
| D07 | Còn câu hỏi thì dừng ngay, chưa soi | 4 | Vừa | `open_question_stops_before_the_reviewer_is_paid` | Đạt |
| D08 | Bản nháp sạch lỗi vẫn phải chờ người duyệt | 4 | Rất nặng | `clean_draft_still_waits_for_a_person` | Đạt |
| D09 | AI trả lại y nguyên một đoạn chữ mỗi lần | 4 | Vừa | `draft_that_changes_nothing_still_ends` | Đạt |
| D10 | Một agent lỗi, ba agent kia vẫn xong. Thông báo lỗi không lộ nội dung hồ sơ | 1, 4 | Nặng | `one_agent_fails_with_words_and_the_others_finish` | Đạt |
| D11 | Dịch vụ AI chết, cả bốn agent lỗi, không agent nào treo | 4 | Nặng | `all_four_agents_can_fail_without_hanging` | Đạt |
| D12 | Viết lại bị lỗi, vẫn đọc được bản trước | 3 | Vừa | `failed_rewrite_keeps_a_text_to_read` | Đạt |
| D13 | AI trả về trang trống nhưng khai là đủ mọi yêu cầu | 4 | Nặng | `blank_draft_is_not_offered_as_if_it_were_fine` | Đạt |
| D14 | AI dẫn tới yêu cầu không có thật | 4 | Vừa | `requirement_numbers_that_do_not_exist_cover_nothing` | Đạt |
| D15 | Yêu cầu không có câu trích, hoặc câu trích quá dài: nhận việc, tốn tiền rồi lỗi, chạy lại lỗi tiếp | 2, 4 | Nặng | `requirement_is_refused_at_the_start_or_can_be_written` | Đạt |
| D16 | Bản nháp có ký tự ẩn: mất cả bản nháp đã trả tiền | 1, 4 | Vừa | `invisible_zero_character_in_a_draft_does_not_lose_the_draft` | Đạt |
| D17 | Gói đã đóng thầu: duyệt, trả lại, trả lời, "Chạy lại" đều bị chặn và có lời báo. Bản nháp giữ nguyên, vẫn đọc được | 4 | Nặng | `closed_bid_takes_no_reply` | Đạt |
| D18 | Muốn dừng agent đang soạn | 4 | Vừa | | Chưa thử: API chưa có lệnh dừng |
| D19 | Trả lại 50 lần trong một ngày, tốn tiền không giới hạn | 4 | Vừa | | Chưa thử: chưa có mức trần cho cả lượt |
| D20 | Gói thầu không có yêu cầu nào về nhân sự, agent nhân sự vẫn chạy | 4 | Vừa | | Chưa thử: chưa có quy tắc bỏ qua hay báo lỗi |
| D21 | Một trang của hồ sơ mời thầu có câu giống lệnh cho AI: cả bốn agent không được chạy | 3, 4 | Nặng | | Chưa thử: chưa có cách để người dùng xem rồi cho chạy tiếp |
| D22 | Người dùng không trả lời trong nhiều tuần | 4 | Nhẹ | | Chưa thử: chưa có quy tắc nhắc hay đóng |
| D23 | Bản nháp chỉ có ký tự ẩn, nhìn như trang trống | 4 | Nặng | `page_that_only_looks_blank_is_blank` | Đạt |
| D24 | AI trả trang trống một lần: tự viết lại, người dùng chỉ thấy bản tốt | 4 | Vừa | `blank_first_draft_is_written_again` | Đạt |
| D25 | Con số chỉ có trong câu AI hỏi, người dùng không xác nhận: không được coi là có nguồn | 3, 4 | Rất nặng | `number_that_only_the_question_contains_is_no_proof` | Đạt |
| D26 | Câu trích ngắn nhất và dài nhất được phép | 4 | Nhẹ | `shortest_and_longest_allowed_quote_can_be_written` | Đạt |
| D27 | Mức trần số lần gọi AI phải dừng được vòng sửa | 4 | Nặng | `call_limit_stops_the_loop` | Đạt |
| D28 | Lần gọi trước khi trả lời vẫn tính vào mức trần | 4 | Vừa | `calls_before_the_answer_count_for_the_limit` | Đạt |
| D29 | Bắt đầu soạn mà thiếu giờ đóng thầu, giờ không có múi giờ, hoặc năm vô lý: từ chối, không lưu gì | 4 | Vừa | `start_needs_a_real_closing_time`, `start_without_a_closing_time_is_refused` | Đạt |
| D30 | Bắt đầu soạn khi gói đã đóng: từ chối, không lưu gì, không gọi AI. Gia hạn rồi thì bấm lại được | 2, 4 | Nặng | `closed_bid_cannot_be_started` | Đạt |
| D31 | Bấm duyệt đúng khoảnh khắc đóng thầu: tính là đã đóng. Trước đó một phần triệu giây thì còn mở | 4 | Nặng | `bid_closes_at_the_exact_moment` | Đạt |
| D32 | Giờ đóng thầu ghi theo múi giờ khác, nhìn đồng hồ thì tưởng ngược lại | 4 | Nặng | `time_zone_of_the_closing_time_counts` | Đạt |
| D33 | Giờ đóng thầu ghi theo kiểu của Java, có chín số lẻ sau giây | 4 | Vừa | `closing_time_as_java_writes_it` | Đạt |
| D34 | Gói đóng khi AI đang viết: không gọi AI thêm, báo lý do bằng tiếng Việt. Gói khác không bị ảnh hưởng | 4 | Nặng | `bid_that_closes_stops_only_its_own_agent` | Đạt |
| D35 | Gói đóng giữa chừng, sau đó gia hạn rồi "Chạy lại": đi tiếp, không trả tiền lại cho bước đã xong | 2, 4 | Nặng | `extended_bid_goes_on_without_paying_twice` | Đạt |
| D36 | Gói đóng đúng lúc AI đang ở lượt gọi cuối: bản nháp vẫn đọc được, không ai duyệt được | 2, 4 | Vừa | `bid_that_closes_during_the_last_call_keeps_the_draft` | Đạt |
| D37 | Dịch vụ đang bận, mục phải xếp hàng, tới lượt thì gói đã đóng: không gọi AI lần nào | 4 | Nặng | `agent_that_was_waiting_in_line_costs_nothing` | Đạt |
| D38 | Trả lời câu hỏi kịp giờ rồi gói đóng, sau đó gia hạn: câu trả lời còn và chỉ dùng một lần | 1, 3 | Nặng | `answer_given_in_time_is_kept_for_the_extension` | Đạt |
| D39 | Gia hạn kèm lệnh duyệt: có tác dụng ngay cho lệnh đó và cho mọi mục khác của lượt | 3, 4 | Nặng | `extension_counts_at_once_and_for_the_whole_team` | Đạt |
| D40 | Giờ đóng thầu dời lên sớm và đã qua: mọi mục của lượt đều đóng, kể cả sau khi khởi động lại | 1, 4 | Nặng | `earlier_closing_time_counts_for_the_whole_team` | Đạt |
| D41 | Công ty khác gửi giờ đóng thầu mới vào lượt của mình, để đóng hoặc để mở: không có tác dụng | 3, 4 | Rất nặng | `another_company_cannot_move_the_closing_time` | Đạt |
| D42 | Giờ mới trong lệnh trả lời bị sai: từ chối và không đổi gì. Để trống thì giữ giờ cũ | 3 | Vừa | `unreadable_closing_time_in_a_reply_changes_nothing` | Đạt |
| D43 | Một mục đang soạn, người dùng gia hạn khi duyệt mục khác: mục đang soạn phải làm tiếp | 3, 4 | Nặng | `extension_reaches_an_agent_that_is_working` | Đạt |
| D44 | Một mục đang soạn, giờ đóng thầu dời lên sớm và đã qua: không được gọi AI thêm | 4 | Nặng | `earlier_closing_time_stops_an_agent_that_is_working` | Đạt |
| D45 | Mục soạn xong sau khi gia hạn không được làm giờ cũ quay lại | 3, 4 | Vừa | `agent_that_finishes_later_does_not_bring_the_old_time_back` | Đạt |
| D46 | Mất điện khi đang soạn, bật lại thì gói đã đóng: báo đã đóng, không gọi AI. Gia hạn thì đi tiếp được | 1, 2, 4 | Nặng | `unfinished_draft_fails_after_the_restart_without_a_call` | Đạt |
| D47 | Duyệt kịp giờ rồi mất điện, bật lại thì gói đã đóng: lệnh duyệt vẫn được tính | 1, 3 | Rất nặng | `approval_given_in_time_counts_after_the_restart` | Đạt |
| D48 | Gia hạn xong thì mất điện: bật lại vẫn nhớ giờ mới | 1, 4 | Nặng | `extension_survives_a_power_cut` | Đạt |

Về D27 và D28: dùng bình thường thì một bản nháp tốn nhiều nhất 7 lần gọi (1 lần viết kèm câu hỏi, rồi 3 lần viết và 3 lần soi), nên không bao giờ chạm mức trần 8. Hai test này hạ mức trần xuống để thử. Lần gọi bị lỗi rồi "Chạy lại" không được tính vào số này.

## Câu hỏi cần bạn quyết

1. Một bước làm sập dịch vụ mấy lần thì dừng và báo lỗi (T14)?
2. Đã quyết ngày 31/12/2026: gói đã đóng thầu thì chặn cả soạn và duyệt, vẫn cho đọc (D17, D29 tới D48).
3. Hai lượt cùng một mục đều được duyệt thì lấy bản nào (L22)?
4. Trang có câu giống lệnh cho AI: chặn cả bốn agent, hay chỉ agent dùng trang đó? Ai được cho qua (D21)?
5. Có cần nút "không có dữ liệu" khi trả lời, nút dừng, và nút mở lại mục đã duyệt không (N32, D18, N34)?
6. Lỗi nặng ghi sai số trang: vẫn bỏ, hay giữ lại và để trống số trang (N35)?
7. Có đặt mức trần tiền hoặc số lần trả lại cho một lượt không (D19)?
8. Dữ liệu công ty đổi giữa chừng thì agent dùng bản mới hay bản lúc bắt đầu (L21)?
9. Agent không có yêu cầu nào thì bỏ qua hay báo lỗi (D20)?
10. Bộ chặn nhầm một bản nháp không có giá: có cho người dùng xác nhận "đây không phải giá" không, hay vẫn khóa hẳn (N44)?
11. Bản nháp trống: có được duyệt khi người dùng chấp nhận lỗi không? Theo quy tắc hiện nay là được.
12. AI báo quá giờ đúng lúc database đang mất thì người dùng thấy "lỗi hệ thống", không thấy lý do thật. Có cần giữ lý do thật không? "Chạy lại" vẫn dùng được (T19).
13. Gói đóng đúng lúc AI đang ở lượt gọi cuối, bản nháp đã xong: báo lỗi "gói đã đóng", hay để "chờ duyệt" nhưng không duyệt được như hiện nay (D36)?
14. Có lượt soạn cũ nào phải giữ khi cập nhật bản có giờ đóng thầu không (T28)?

## Chạy lại

```bash
cd ai-service
ANTOVA_TEST_DATABASE_URL=<database chỉ dùng để thử> python -m pytest -q tests/scenarios
```

Mất khoảng một phút rưỡi tới hai phút. Không có biến này thì chỉ chạy phần không cần database, và các test tắt đột ngột bị bỏ qua.
