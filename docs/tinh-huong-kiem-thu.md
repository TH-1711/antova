# Tình huống kiểm thử cho đội agent soạn hồ sơ

Danh sách các tình huống khó mà người dùng có thể gặp, và kết quả thử trên mã ngày 31/12/2026. Người viết test không phải người viết mã, và không sửa mã.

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
| Chưa làm | Quy tắc mới chốt, mã chưa có. Test đã viết sẵn và đang báo hỏng |
| Chưa thử | Chưa có test, lý do ghi ở cột cuối |

Mức nặng: **Rất nặng** là hồ sơ có thể sai hoặc lộ giá mà không ai biết. **Nặng** là kẹt việc hoặc mất tiền. **Vừa** là gây bực, làm lại được. **Nhẹ** là hiếm gặp.

Test nằm ở `ai-service/tests/scenarios/`. Mỗi bảng ghi tên file, cột "Test" ghi tên hàm, bỏ chữ `test_` ở đầu.

## Việc cần sửa trước

| Thứ tự | Lỗi | Mã |
|---|---|---|
| 1 | Mất điện đúng lúc đang lưu: bật lại thì mục **tự thành "đã duyệt"**, có khi chưa có chữ nào | T02, T04 |
| 2 | AI vẫn hỏi được giá dự thầu nếu dùng từ khác. Người dùng gõ "bỏ thầu 1.850.000.000 đồng" cũng không bị chặn | N18, N19 |
| 3 | Database ngắt vài giây: mục báo "đang soạn" mãi cho tới khi có người khởi động lại dịch vụ | T08 |
| 4 | Cùng là "phiên bản 1" nhưng chữ bên dưới đã đổi, nên có thể duyệt nhầm bản chưa đọc | N03, N04 |
| 5 | Người dùng trả lời, nhưng AI không biết đó là trả lời cho câu hỏi nào | N12, N13 |
| 6 | Bản nháp trống vẫn được đưa ra như bản tốt | D13 |

## Ý 1. Tắt đột ngột

Các test này tắt hẳn tiến trình thật hoặc cắt kết nối database thật, không giả vờ. T01 tới T04, T12, T13 và L01 thử tắt ở **mọi** lần lưu và mọi lần gọi AI. File `test_crash_at_every_save.py` (T01 tới T04, T12, T13), `test_crash_whole_team.py` (T05 tới T07), `test_database_outage.py` (T08 tới T10), `test_run_again.py` (T11).

| Mã | Tình huống người dùng gặp | Ý chính | Mức nặng | Test | Kết quả |
|---|---|---|---|---|---|
| T01 | Mất điện ở bất kỳ lúc nào, bật lại rồi làm nốt tới khi duyệt | 1 | Nặng | `every_task_can_still_be_brought_to_the_end` | Đạt |
| T02 | Mất điện đúng lúc đang lưu, bật lại thì mục đã "duyệt" dù chưa ai bấm | 1, 4 | Rất nặng | `a_crash_never_approves_a_draft` | **Hỏng** |
| T03 | Đã được báo "đã nhận" rồi mất điện: lượt soạn, ghi chú, câu trả lời, lệnh duyệt phải còn | 1, 3 | Rất nặng | `confirmed_work_is_never_lost` | Đạt |
| T04 | Bản nháp cuối phải giống như chưa từng mất điện | 1, 2 | Rất nặng | `final_draft_is_the_same_as_without_a_crash` | **Hỏng**, do T02 |
| T05 | Bốn agent ở bốn trạng thái: chờ người, lỗi, đang gọi AI, đã duyệt. Mất điện rồi bật lại | 1, 2 | Nặng | `four_agents_in_four_states_come_back_as_they_were` | Đạt |
| T06 | Mất điện ba lần liền ở cùng một lượt gọi AI | 1, 2 | Nặng | `three_power_cuts_in_a_row_during_the_same_model_call` | Đạt |
| T07 | Đóng máy khi còn câu hỏi, đêm máy chủ khởi động lại, sáng hôm sau trả lời. Thử cả tắt ngang và tắt bình thường | 1, 3 | Nặng | `real_server_keeps_the_run_and_its_question` | Đạt |
| T08 | Database ngắt vài giây khi AI đang soạn hoặc đang soi | 1 | Nặng | `agent_does_not_hang_after_a_short_outage` | **Hỏng** |
| T09 | Database ngắt đúng lúc gửi trả lời, người dùng bấm gửi lại | 1, 3 | Nặng | `reply_during_an_outage_can_be_sent_again` | Đạt |
| T10 | Mở trang ngay sau khi database chạy lại | 1 | Vừa | `draft_can_be_read_right_after_an_outage` | **Hỏng** |
| T11 | Mất dữ liệu đã lưu của một agent, ba agent kia còn nguyên | 1 | Vừa | `one_lost_section_does_not_hide_the_other_three` | **Hỏng** |
| T12 | Mất điện trong lúc đang "Chạy lại" một mục lỗi | 1, 2 | Nặng | Sáu test của `test_crash_at_every_save.py`, nhánh `retry` | Chưa làm |
| T13 | Mất điện trước khi lượt soạn được lưu: không được tốn tiền | 1, 2 | Vừa | `nothing_is_spent_when_the_start_was_not_saved` | Đạt |
| T14 | Một bước lần nào chạy cũng làm sập dịch vụ, bật lại lại sập | 1, 4 | Nặng | | Chưa thử: chưa có quy tắc sau mấy lần thì thôi |
| T15 | Mất điện ngay sau khi bấm bắt đầu, trang chưa nhận được mã lượt soạn | 1, 2 | Nặng | | Chưa thử: chưa có API tìm lượt soạn theo gói thầu |
| T16 | Database chưa bật khi dịch vụ AI khởi động | 1 | Vừa | | Chưa thử: đọc mã thì cả dịch vụ không lên, kể cả phần không cần database. Cần chốt có chấp nhận không |
| T17 | Cập nhật phần mềm, bản cũ và bản mới cùng chạy một lúc | 1, 2 | Nặng | | Chưa thử: tài liệu bàn giao đã cấm chạy hai bản |
| T18 | Máy chủ chỉ cho 10 tới 30 giây để tắt, trong khi một lượt gọi AI có thể tới 55 giây | 1, 2 | Nhẹ | | Chưa thử: tùy cách triển khai. Hậu quả giống T01, mất một lượt gọi |

## Ý 2. Chạy lại đúng

File `test_run_again.py` (L03 tới L10), `test_retry.py` (L11 tới L20), L01 ở `test_crash_at_every_save.py`, L02 ở `test_stopping.py`.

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
| L10 | Bản nháp chờ ba tuần, chứng chỉ hết hạn trong lúc đó, người dùng trả lại bản nháp | 2, 3 | Nặng | `document_that_expired_while_the_draft_waited_is_noticed` | **Hỏng** |
| L11 | AI lỗi giữa chừng, bấm "Chạy lại": đi tiếp từ bước lỗi, không làm lại bước đã xong | 2 | Nặng | `retry_goes_on_from_the_failed_step` | Chưa làm |
| L12 | Lỗi khi đang viết lại theo ghi chú, "Chạy lại" vẫn nhớ ghi chú | 2, 3 | Nặng | `retry_after_a_returned_draft_uses_the_version_on_the_screen` | Chưa làm |
| L13 | "Chạy lại" một mục, ba mục kia không đổi | 2 | Vừa | `retry_leaves_the_other_agents_alone` | Chưa làm |
| L14 | Bấm "Chạy lại" sáu lần liền | 2 | Nặng | `double_click_on_retry_runs_once` | Chưa làm |
| L15 | Bấm "Chạy lại" ở mục không lỗi | 2 | Vừa | `retry_is_only_for_failed_tasks` | Chưa làm |
| L16 | Duyệt, trả lại hoặc trả lời ở mục đang lỗi | 2, 4 | Nặng | `failed_task_takes_no_other_reply` | Đạt |
| L17 | "Chạy lại" vẫn lỗi, bấm lần nữa | 2 | Vừa | `retry_may_fail_again_and_be_tried_again` | Chưa làm |
| L18 | Mục lỗi, dịch vụ khởi động lại: không tự chạy, chờ người bấm | 2, 4 | Nặng | `failed_task_waits_for_the_user_after_a_restart` | Chưa làm |
| L19 | Lượt tạo ở chế độ dữ liệu mẫu, dịch vụ nay chạy AI thật | 2 | Nặng | `retry_in_another_ai_mode_is_refused` | Chưa làm |
| L20 | Đã mở lượt mới đang soạn, quay lại "Chạy lại" lượt cũ | 2 | Vừa | `retry_waits_for_a_newer_run_of_the_same_section` | Chưa làm |
| L21 | Thêm hợp đồng vào kho năng lực sau khi đã bắt đầu soạn | 2, 3 | Vừa | | Chưa thử: chưa có quy tắc. Hiện agent dùng dữ liệu lúc bắt đầu |
| L22 | Hai lượt soạn cùng một mục, cùng chờ duyệt, rồi cả hai được duyệt | 2, 3 | Nặng | | Chưa thử: chưa có quy tắc bản nào vào hồ sơ |
| L23 | Cập nhật phần mềm trong lúc có bản nháp đang chờ | 1, 2 | Vừa | | Chưa thử: chưa có phiên bản thứ hai của dữ liệu để thử |

## Ý 3. Hỏi và nghe người dùng

File `test_user_replies.py` (N01 tới N11), `test_questions.py` (N12 tới N21), `test_approval_rules.py` (N22 tới N30).

| Mã | Tình huống người dùng gặp | Ý chính | Mức nặng | Test | Kết quả |
|---|---|---|---|---|---|
| N01 | Hai đồng nghiệp cùng lúc: một người duyệt, một người trả lại | 3 | Nặng | `two_colleagues_approve_and_return_at_the_same_moment` | Đạt |
| N02 | Màn hình cũ, bấm duyệt bản đã bị thay | 3 | Rất nặng | `old_screen_cannot_approve_the_new_draft` | Đạt |
| N03 | Mở trang khi AI còn đang sửa, một giờ sau bấm duyệt "phiên bản 1". Chữ đã đổi, số phiên bản thì không | 3 | Rất nặng | `one_version_number_stands_for_one_text` | **Hỏng** |
| N04 | Mở trang đúng lúc đồng nghiệp trả lại: thấy số phiên bản mới, chữ cũ, và nút duyệt | 3 | Vừa | `page_opened_during_a_colleagues_return_is_not_a_mix` | **Hỏng** |
| N05 | Trả lại một mục, ba mục kia không đổi | 3 | Nặng | `returning_one_section_leaves_the_others_alone` | Đạt |
| N06 | Duyệt mục đã xong trong khi mục khác còn đang soạn | 3 | Vừa | `finished_section_can_be_approved_while_another_is_written` | Đạt |
| N07 | Bấm tiếp vào mục đã duyệt | 3, 4 | Nặng | `approved_section_is_closed` | Đạt |
| N08 | Trả lại lần hai với ghi chú khác | 3 | Vừa | `second_return_follows_the_newest_note` | Đạt |
| N09 | Gửi lệnh lạ, ghi chú trống, ghi chú quá dài, số phiên bản vô lý | 3 | Vừa | `nonsense_is_refused_and_changes_nothing` | Đạt |
| N10 | Công ty khác mở hoặc duyệt lượt soạn của mình | 3 | Rất nặng | `unknown_run_and_agent_are_not_found` | Đạt |
| N11 | Dán chữ từ PDF hỏng, có ký tự ẩn mà database không lưu được | 3 | Vừa | `text_copied_from_a_broken_pdf_is_never_a_server_error` | **Hỏng** |
| N12 | AI hỏi doanh thu, người dùng trả lời "7". AI không được cho biết "7" là trả lời câu nào | 3 | Nặng | `writer_learns_which_question_was_answered` | **Hỏng** |
| N13 | AI hỏi cả doanh thu và hợp đồng, người dùng trả lời cả hai. AI vẫn bị báo là thiếu hợp đồng | 3 | Vừa | `one_reply_answers_questions_of_both_kinds` | **Hỏng** |
| N14 | Trả lời vô ích: "Không biết", "?" | 3, 4 | Vừa | `useless_answer_ends_in_a_draft_and_not_in_another_question` | Đạt |
| N15 | Trả lời bằng con số, bản nháp được dùng số đó | 3 | Nặng | `number_from_the_answer_may_be_used_in_the_draft` | Đạt |
| N16 | Duyệt khi còn câu hỏi | 3, 4 | Nặng | `section_with_open_questions_cannot_be_approved` | Đạt |
| N17 | Trả lời cùng một câu hỏi hai lần | 2, 3 | Vừa | `second_answer_to_the_same_question_is_refused` | Đạt |
| N18 | Lỡ gõ giá dự thầu vào câu trả lời hoặc ghi chú. "Giá dự thầu" và "chào thầu" bị chặn, "bỏ thầu" thì lọt | 3 | Rất nặng | `bid_price_in_a_reply_never_reaches_the_model` | **Hỏng** |
| N19 | AI hỏi giá bằng từ khác: "chào thầu bao nhiêu tiền?", "chào giá", "giảm giá". Câu hỏi vẫn hiện cho người dùng | 3 | Rất nặng | `agent_never_asks_for_the_bid_price` | **Hỏng** |
| N20 | Hồ sơ lớn sát mức cho phép, AI hỏi, nhưng trả lời gì cũng bị báo quá dài | 3, 4 | Vừa | `question_can_still_be_answered_when_the_bid_is_as_big_as_allowed` | **Hỏng** |
| N21 | Không trả lời câu hỏi mà trả lại bản nháp | 3 | Vừa | `returning_instead_of_answering_is_possible` | Đạt |
| N22 | Duyệt bản nháp có giá dự thầu: luôn bị chặn | 3, 4 | Rất nặng | `draft_with_a_bid_price_is_never_approved` | Chưa làm |
| N23 | Vừa có giá vừa có lỗi khác, người dùng chấp nhận lỗi: vẫn bị chặn vì giá | 3, 4 | Rất nặng | `price_wins_over_accepted_problems` | Chưa làm |
| N24 | Trả lại, bản mới sạch giá thì duyệt được | 3 | Nặng | `approval_works_again_once_the_price_is_gone` | Chưa làm |
| N25 | Trả lại mà giá vẫn còn | 3, 4 | Rất nặng | `price_that_stays_after_a_return_is_still_refused` | Chưa làm |
| N26 | Khởi động lại rồi mới bấm duyệt bản có giá | 1, 3 | Rất nặng | `price_is_still_refused_after_a_restart` | Chưa làm |
| N27 | Bản nháp có số bịa: chỉ duyệt được khi người dùng nói rõ là chấp nhận | 3, 4 | Rất nặng | `blocking_problem_needs_an_explicit_yes` | Chưa làm |
| N28 | Người soi nêu lỗi nặng: cũng phải nói rõ là chấp nhận | 3, 4 | Nặng | `reviewer_blocker_also_needs_an_explicit_yes` | Chưa làm |
| N29 | Chấp nhận lỗi của bản cũ không được tính cho bản mới | 3 | Nặng | `yes_for_one_draft_does_not_count_for_the_next` | Chưa làm |
| N30 | Chỉ còn gợi ý, không có lỗi nặng: duyệt bình thường | 3 | Vừa | `suggestions_do_not_stand_in_the_way` | Đạt |
| N31 | Trả lời "1,85 tỷ" trống không, không có chữ "giá dự thầu" | 3 | Rất nặng | | Chưa thử: con số trần không có dấu hiệu để nhận ra. Chặn từ câu hỏi (N19) là chính |
| N32 | Trả lời "công ty không có": hiện được lưu như một dữ liệu của công ty | 3 | Vừa | | Chưa thử: chưa có cách trả lời "không có" riêng |
| N33 | Cần biết ai đã duyệt | 3 | Vừa | | Chưa thử: API chưa nhận tên người bấm |
| N34 | Duyệt nhầm, muốn mở lại | 3 | Vừa | | Chưa thử: chưa có quy tắc |
| N35 | Người soi nêu lỗi nặng nhưng ghi sai số trang: lỗi bị bỏ, người dùng không thấy | 3, 4 | Nặng | | Chưa thử: tài liệu API đang quy định bỏ. Nên xem lại |

## Ý 4. Biết điểm dừng

File `test_stopping.py` (D01 tới D05, D07 tới D09), `test_questions.py` (D06), `test_bad_model_replies.py` (D10 tới D16).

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
| D13 | AI trả về trang trống nhưng khai là đủ mọi yêu cầu | 4 | Nặng | `blank_draft_is_not_offered_as_if_it_were_fine` | **Hỏng** |
| D14 | AI dẫn tới yêu cầu không có thật | 4 | Vừa | `requirement_numbers_that_do_not_exist_cover_nothing` | Đạt |
| D15 | Yêu cầu không có câu trích, hoặc câu trích quá dài: nhận việc, tốn tiền rồi lỗi, chạy lại lỗi tiếp | 2, 4 | Nặng | `requirement_is_refused_at_the_start_or_can_be_written` | **Hỏng** |
| D16 | Bản nháp có ký tự ẩn: mất cả bản nháp đã trả tiền | 1, 4 | Vừa | `invisible_zero_character_in_a_draft_does_not_lose_the_draft` | **Hỏng** |
| D17 | Gói thầu đã đóng mà agent vẫn soạn hoặc vẫn duyệt được | 4 | Nặng | | Chưa thử: agent không nhận giờ đóng thầu, chưa có quy tắc |
| D18 | Muốn dừng agent đang soạn | 4 | Vừa | | Chưa thử: API chưa có lệnh dừng |
| D19 | Trả lại 50 lần trong một ngày, tốn tiền không giới hạn | 4 | Vừa | | Chưa thử: chưa có mức trần cho cả lượt |
| D20 | Gói thầu không có yêu cầu nào về nhân sự, agent nhân sự vẫn chạy | 4 | Vừa | | Chưa thử: chưa có quy tắc bỏ qua hay báo lỗi |
| D21 | Một trang của hồ sơ mời thầu có câu giống lệnh cho AI: cả bốn agent không được chạy | 3, 4 | Nặng | | Chưa thử: chưa có cách để người dùng xem rồi cho chạy tiếp |
| D22 | Người dùng không trả lời trong nhiều tuần | 4 | Nhẹ | | Chưa thử: chưa có quy tắc nhắc hay đóng |

## Câu hỏi cần bạn quyết

1. Một bước làm sập dịch vụ mấy lần thì dừng và báo lỗi (T14)?
2. Gói đã đóng thầu thì có chặn soạn và duyệt không (D17)?
3. Hai lượt cùng một mục đều được duyệt thì lấy bản nào (L22)?
4. Trang có câu giống lệnh cho AI: chặn cả bốn agent, hay chỉ agent dùng trang đó? Ai được cho qua (D21)?
5. Có cần nút "không có dữ liệu" khi trả lời, nút dừng, và nút mở lại mục đã duyệt không (N32, D18, N34)?
6. Lỗi nặng ghi sai số trang: vẫn bỏ, hay giữ lại và để trống số trang (N35)?
7. Có đặt mức trần tiền hoặc số lần trả lại cho một lượt không (D19)?
8. Dữ liệu công ty đổi giữa chừng thì agent dùng bản mới hay bản lúc bắt đầu (L21)?
9. Agent không có yêu cầu nào thì bỏ qua hay báo lỗi (D20)?

## Chạy lại

```bash
cd ai-service
ANTOVA_TEST_DATABASE_URL=<database chỉ dùng để thử> python -m pytest -q tests/scenarios
```

Mất khoảng một phút. Không có biến này thì chỉ chạy phần không cần database, và các test tắt đột ngột bị bỏ qua.
