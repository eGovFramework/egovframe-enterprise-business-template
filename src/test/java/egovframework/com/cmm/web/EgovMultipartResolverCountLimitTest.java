package egovframework.com.cmm.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockPart;
import org.springframework.web.multipart.MultipartHttpServletRequest;

/**
 * EgovMultipartResolver 의 파일 개수 제한을 확인한다.
 * globals.properties 기준 : maxFileCount = 10 (실제 파일만 계산, 폼 필드·빈 파일 입력 제외).
 */
class EgovMultipartResolverCountLimitTest {

	private final EgovMultipartResolver resolver = new EgovMultipartResolver();

	@Test
	@DisplayName("게시판처럼 폼 필드가 10개를 넘어도 파일이 10개 이하이면 허용한다")
	void manyFormFieldsWithFewFilesAllowed() {
		MultipartHttpServletRequest result = resolver.resolveMultipart(request(30, 3, 0));

		assertEquals(30, result.getParameterMap().size());
		assertEquals(3, result.getMultiFileMap().size());
	}

	@Test
	@DisplayName("파일이 10개를 넘으면 차단한다")
	void moreThanMaxFilesRejected() {
		assertThrows(SecurityException.class, () -> resolver.resolveMultipart(request(5, 11, 0)));
	}

	@Test
	@DisplayName("선택하지 않은 빈 파일 입력은 파일 개수에 포함하지 않는다")
	void emptyFileInputsNotCounted() {
		MultipartHttpServletRequest result = resolver.resolveMultipart(request(5, 10, 20));

		// 빈 파일 입력이 있어도 거부되지 않고, 내용 있는 파일 10개만 남는다
		long nonEmptyFiles = result.getMultiFileMap().values().stream()
				.flatMap(List::stream).filter(file -> !file.isEmpty()).count();
		assertEquals(10, nonEmptyFiles);
	}

	/** 폼 필드 fields 개, 내용 있는 .png 파일 files 개, 빈 파일 입력 emptyFiles 개로 multipart 요청을 만든다. */
	private static MockHttpServletRequest request(int fields, int files, int emptyFiles) {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/cop/bbs/insertBoardArticle.do");
		request.setContentType("multipart/form-data; boundary=egovBoundary");
		for (int i = 0; i < fields; i++) {
			request.addPart(new MockPart("field" + i, ("value" + i).getBytes(StandardCharsets.UTF_8)));
		}
		for (int i = 0; i < files; i++) {
			request.addPart(new MockPart("file_" + i, "image" + i + ".png", "png-content".getBytes(StandardCharsets.UTF_8)));
		}
		for (int i = 0; i < emptyFiles; i++) {
			request.addPart(new MockPart("empty_" + i, "", new byte[0]));
		}
		return request;
	}
}
