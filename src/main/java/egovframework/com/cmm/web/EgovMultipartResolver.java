package egovframework.com.cmm.web;

/*
 * Copyright 2001-2006 The Apache Software Foundation.
 *
 * Licensed under the Apache License, Version 2.0 (the ";License&quot;);
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS"; BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import java.io.UnsupportedEncodingException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.ServletContext;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileUpload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.commons.CommonsMultipartFile;
import org.springframework.web.multipart.commons.CommonsMultipartResolver;

import egovframework.com.cmm.service.EgovProperties;
import egovframework.let.utl.fcc.service.EgovFileUploadUtil;

/**
 * 실행환경의 파일업로드 처리를 위한 기능 클래스
 *
 * <pre>
 * 2009.03.25 이삼섭 최초 생성
 * 2011.06.11 서준식 스프링 3.0 업그레이드 API변경으로인한 수정
 * 2020.10.27 신용호 예외처리 수정
 * 2020.10.29 신용호 허용되지 않는 확장자 업로드 제한 (globals.properties > Globals.fileUpload.Extensions)
 * 2025.07.01 유지보수 파일 개수 제한(Globals.fileUpload.maxFileCount) 추가
 * 2026.11.29 유지보수 파일명 없는 파일·확장자 없는 파일은 화이트리스트 설정과 무관하게 차단 (5.1.0 과 동일)
 * 2026.11.30 유지보수 파일 개수(maxFileCount)는 실제 파일만 계산하고, 파싱 단계 제한은 전체 파트 수(maxPartCount)로 분리
 * </pre>
 *
 * @author 공통서비스개발팀 이삼섭
 * @since 2009.06.01
 */
public class EgovMultipartResolver extends CommonsMultipartResolver {

	private static final Logger LOGGER = LoggerFactory.getLogger(EgovMultipartResolver.class);

	/** 파일 개수 제한 기본값 (Globals.fileUpload.maxFileCount 미설정 시) */
	private static final long DEFAULT_MAX_FILE_COUNT = 10L;

	/** 요청당 전체 파트(폼 필드 + 파일) 개수 제한 기본값 (Globals.fileUpload.maxPartCount 미설정 시) */
	private static final long DEFAULT_MAX_PART_COUNT = 100L;

	public EgovMultipartResolver() {
	}

	/**
	 * 첨부파일 처리를 위한 multipart resolver를 생성한다.
	 */
	public EgovMultipartResolver(ServletContext servletContext) {
		super(servletContext);
	}

	/**
	 * 요청당 최대 파트 개수(Globals.fileUpload.maxPartCount)를 commons-fileupload 에 적용한다.
	 * commons-fileupload 의 fileCountMax 는 파일뿐 아니라 폼 필드까지 센다. 게시판 등록 화면은 폼 필드만 20개가 넘으므로
	 * 여기에 파일 개수(maxFileCount)를 쓰면 정상 요청이 거부된다. 파싱 단계에서는 전체 파트 수로 DoS 를 막고,
	 * 파일 개수는 parseFileItems 에서 실제 파일만 세어 제한한다 (5.1.0 과 동일한 의미).
	 */
	@Override
	protected FileUpload prepareFileUpload(String encoding) {
		FileUpload fileUpload = super.prepareFileUpload(encoding);
		fileUpload.setFileCountMax(getMaxPartCount());
		return fileUpload;
	}

	/**
	 * multipart에 대한 parsing을 처리한다.
	 * 허용되지 않는 확장자(Globals.fileUpload.Extensions) 의 파일은 SecurityException 으로 차단한다.
	 */
	@Override
	protected MultipartParsingResult parseFileItems(List<FileItem> fileItems, String encoding) {

		MultiValueMap<String, MultipartFile> multipartFiles = new LinkedMultiValueMap<String, MultipartFile>();
		Map<String, String[]> multipartParameters = new HashMap<String, String[]>();
		Map<String, String> mpParamContentTypes = new HashMap<String, String>();
		String whiteListFileUploadExtensions = EgovProperties.getProperty("Globals.fileUpload.Extensions");

		LOGGER.debug("File upload validation - Whitelist extensions: {}", whiteListFileUploadExtensions);

		long maxFileCount = getMaxFileCount();
		long fileCount = 0;

		for (FileItem fileItem : fileItems) {

			if (fileItem.isFormField()) {

				String value;
				if (encoding != null) {
					try {
						value = fileItem.getString(encoding);
					} catch (UnsupportedEncodingException ex) {
						LOGGER.warn("Could not decode multipart item '{}' with encoding '{}': using platform default",
								fileItem.getFieldName(), encoding);
						value = fileItem.getString();
					}
				} else {
					value = fileItem.getString();
				}
				String[] curParam = multipartParameters.get(fileItem.getFieldName());
				if (curParam == null) {
					// simple form field
					multipartParameters.put(fileItem.getFieldName(), new String[] { value });
				} else {
					// array of simple form fields
					String[] newParam = StringUtils.addStringToArray(curParam, value);
					multipartParameters.put(fileItem.getFieldName(), newParam);
				}

				// contentType 입력
				mpParamContentTypes.put(fileItem.getFieldName(), fileItem.getContentType());
			} else {

				CommonsMultipartFile file = createMultipartFile(fileItem);
				multipartFiles.add(file.getName(), file);

				LOGGER.debug("Found multipart file [{}] of size {} bytes with original filename [{}], stored {}",
						file.getName(), file.getSize(), file.getOriginalFilename(), file.getStorageDescription());

				if (file.getSize() > 0) {
					// 빈 파일 입력(선택하지 않은 file 필드)은 제외하고 실제 파일만 센다 (5.1.0 과 동일)
					if (++fileCount > maxFileCount) {
						LOGGER.warn("File count exceeds maximum allowed count [{}]", maxFileCount);
						throw new SecurityException("File count exceeds maximum allowed count: " + maxFileCount);
					}
					validateFile(file, whiteListFileUploadExtensions);
				}
			}
		}

		return new MultipartParsingResult(multipartFiles, multipartParameters, mpParamContentTypes);
	}

	/**
	 * 개별 파일의 보안 검증(확장자 화이트리스트)을 수행한다.
	 *
	 * @param file 검증할 파일
	 * @param whiteListFileUploadExtensions 허용된 파일 확장자 목록(. 포함, 콤마 구분)
	 * @throws SecurityException 보안 검증 실패 시
	 */
	private void validateFile(MultipartFile file, String whiteListFileUploadExtensions) {
		String fileName = file.getOriginalFilename();

		// 파일명이 없는 파일은 처리 불가 (5.1.0 과 동일)
		if (fileName == null || fileName.trim().isEmpty()) {
			LOGGER.warn("File name is null or empty");
			throw new SecurityException("File name is null or empty");
		}

		String fileExtension = EgovFileUploadUtil.getFileExtension(fileName);
		LOGGER.debug("Validating file: {} with extension: {}", fileName, fileExtension);

		// 확장자가 없는 경우 처리 불가
		if (fileExtension == null || fileExtension.trim().isEmpty()) {
			LOGGER.warn("File extension not found for file: {}", fileName);
			throw new SecurityException("[No file extension] File extension not allowed.");
		}

		// 화이트리스트 미설정 시 업로드를 허용하지 않는다(fail-closed).
		if (whiteListFileUploadExtensions == null || whiteListFileUploadExtensions.trim().isEmpty()) {
			LOGGER.warn("No file extension whitelist configured (Globals.fileUpload.Extensions)");
			throw new SecurityException("File extension whitelist is not configured.");
		}

		for (String allowedExt : whiteListFileUploadExtensions.split(",")) {
			String trimmedExt = allowedExt.trim().toLowerCase();
			if (trimmedExt.startsWith(".")) {
				trimmedExt = trimmedExt.substring(1);
			}
			if (trimmedExt.equals(fileExtension.toLowerCase())) {
				LOGGER.debug("File extension allowed.");
				return;
			}
		}

		LOGGER.warn("File extension [{}] not allowed for file: {}", fileExtension, fileName);
		throw new SecurityException("[" + fileExtension + "] File extension not allowed.");
	}

	/**
	 * 최대 파일 개수를 반환한다.
	 *
	 * @return 최대 파일 개수
	 */
	private long getMaxFileCount() {
		String maxFileCountStr = EgovProperties.getProperty("Globals.fileUpload.maxFileCount");
		if (StringUtils.hasText(maxFileCountStr)) {
			try {
				return Long.parseLong(maxFileCountStr.trim());
			} catch (NumberFormatException e) {
				LOGGER.warn("Invalid maxFileCount configuration: {}, using default", maxFileCountStr);
			}
		}
		return DEFAULT_MAX_FILE_COUNT;
	}

	/**
	 * 요청당 최대 파트(폼 필드 + 파일) 개수를 반환한다.
	 * globals.properties 에 키가 없으면 EgovProperties 가 예외를 던지므로 기본값을 사용한다.
	 *
	 * @return 최대 파트 개수
	 */
	private long getMaxPartCount() {
		String maxPartCountStr;
		try {
			maxPartCountStr = EgovProperties.getProperty("Globals.fileUpload.maxPartCount");
		} catch (RuntimeException e) {
			LOGGER.warn("maxPartCount is not configured, using default {}", DEFAULT_MAX_PART_COUNT);
			return DEFAULT_MAX_PART_COUNT;
		}
		if (StringUtils.hasText(maxPartCountStr)) {
			try {
				return Long.parseLong(maxPartCountStr.trim());
			} catch (NumberFormatException e) {
				LOGGER.warn("Invalid maxPartCount configuration: {}, using default", maxPartCountStr);
			}
		}
		return DEFAULT_MAX_PART_COUNT;
	}

}
