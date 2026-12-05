package com.hzbank.risk.newsagent.util;

import cn.hutool.core.date.DatePattern;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelReader;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.annotation.ExcelIgnore;
import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.converters.Converter;
import com.alibaba.excel.metadata.Head;
import com.alibaba.excel.read.metadata.ReadSheet;
import com.alibaba.excel.write.builder.ExcelWriterBuilder;
import com.alibaba.excel.write.builder.ExcelWriterSheetBuilder;
import com.alibaba.excel.write.merge.AbstractMergeStrategy;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.metadata.style.WriteCellStyle;
import com.alibaba.excel.write.metadata.style.WriteFont;
import com.alibaba.excel.write.style.HorizontalCellStyleStrategy;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.hzbank.risk.newsagent.config.excel.LocalDateConverter;
import com.hzbank.risk.newsagent.config.excel.LocalDateTimeConverter;
import com.hzbank.risk.newsagent.config.excel.LocalTimeConverter;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * EasyExcel 面向业务上层封装
 *
 * @author 小李白 @kf0503
 * @since 2023年1月15日 22点14分
 */
@SuppressWarnings({"unused", "unchecked"})
public class EasyExcelUtils {

    /**
     * 导出 excel 命名中的时间格式 e.g. 某某表格_2020年10月10日.xlsx
     */
    private static final DateTimeFormatter CONCURRENT_FORMATTER = DateTimeFormatter.ofPattern(DatePattern.CHINESE_DATE_PATTERN);

    private static final String EXCEL_FILE_EXTENSION = ".xlsx";

    /**
     * 时间格式转化支持
     */
    public static final Converter<LocalDate> LOCAL_DATE_CONVERTER = new LocalDateConverter();

    public static final Converter<LocalTime> LOCAL_TIME_CONVERTER = new LocalTimeConverter();

    public static final Converter<LocalDateTime> LOCAL_DATE_TIME_CONVERTER = new LocalDateTimeConverter();

    /**
     * 默认审美导出格式
     */
    private static final HorizontalCellStyleStrategy DEFAULT_SHEET_STYLE = getDefaultStyleStrategy();

    public static HorizontalCellStyleStrategy getDefaultStyleStrategy() {
        WriteCellStyle headStyle = new WriteCellStyle();
        WriteFont headFont = new WriteFont();
        headFont.setFontHeightInPoints((short) 12);
        headFont.setFontName("微软雅黑");
        headFont.setBold(false);
        headFont.setColor(IndexedColors.WHITE.getIndex());
        headStyle.setWriteFont(headFont);
        headStyle.setLocked(true);
        headStyle.setWrapped(true);
        headStyle.setHorizontalAlignment(HorizontalAlignment.LEFT);
        headStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        headStyle.setFillPatternType(FillPatternType.SOLID_FOREGROUND);
        headStyle.setFillForegroundColor(IndexedColors.BLUE_GREY.getIndex());
        headStyle.setLeftBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headStyle.setRightBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headStyle.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        WriteCellStyle contentStyle = new WriteCellStyle();
        WriteFont contentFont = new WriteFont();
        contentFont.setFontName("微软雅黑");
        contentFont.setBold(false);
        contentStyle.setWriteFont(contentFont);
        contentStyle.setHorizontalAlignment(HorizontalAlignment.LEFT);
        contentStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        return new HorizontalCellStyleStrategy(headStyle, contentStyle);
    }

    /**
     * 标准 excel 文件名称生成
     *
     * @param excelName 仅 excel 名称
     * @return 标准 excel 文件名
     */
    public static String getStandardExcelName(@Nonnull String excelName) {
        return getAllDesignedExcelName(excelName, "_", CONCURRENT_FORMATTER.format(LocalDateTime.now()), EXCEL_FILE_EXTENSION);
    }

    /**
     * 自定义 excel 文件名称生成 e.g.sheetName_remark.xlsx
     *
     * @param excelName     仅 excel 名称
     * @param limiter       分隔符
     * @param remark        额外标注
     * @param fileExtension 文件扩展名 (windows 需要自带.)
     * @return 自定义 excel 文件名
     */
    public static String getAllDesignedExcelName(@Nonnull String excelName,
                                                 @Nonnull String limiter,
                                                 @Nonnull String remark,
                                                 @Nonnull String fileExtension) {
        return excelName.concat(limiter).concat(remark).concat(fileExtension);
    }

    /**
     * 获取所有 sheet 名
     */
    public static List<String> getSheetNameByWorkbook(@Nonnull ExcelReader excelReader) {
        return excelReader.excelExecutor().sheetList().stream().map(ReadSheet::getSheetName).collect(Collectors.toList());
    }

    /**
     * 验证某个名称的 sheet 是否存在
     */
    public static ReadSheet existSheetBySheetName(@Nonnull ExcelReader excelReader, @Nonnull String sheetName) {
        return excelReader.excelExecutor().sheetList().stream().filter(e -> e.getSheetName().equals(sheetName)).findAny()
                .orElseThrow(() -> new CustomException(-1, "[" + sheetName + "] 不存在"));
    }

    /**
     * @return 差集 如果差集为空表示入参 sheetName 都存在, 有内容表示不存在的 sheet 页页名称
     */
    public static Set<String> existSheetBySheetName(@Nonnull ExcelReader excelReader, @Nonnull Collection<String> sheetName) {
        assert !sheetName.isEmpty();
        Set<String> input = new HashSet<>(sheetName);
        Set<String> allowed = excelReader.excelExecutor().sheetList().stream().map(ReadSheet::getSheetName)
                .collect(Collectors.toSet());
        return Sets.difference(input, allowed);
    }

    /**
     * 捞读取监听器指针
     */
    public static <T> T getAnalysisEventListener(@Nonnull ExcelReader excelReader) {
        return (T) excelReader.analysisContext().analysisEventProcessor();
    }

    /**
     * 配合现行前端框架设置响应信息并返回输出流
     *
     * @param response 响应门面
     * @param fileName 文件名称
     * @return 输出流
     * @throws IOException 标准 IO 异常
     */
    public static OutputStream openEasyExcelWebOutputStream(HttpServletResponse response, String fileName) throws IOException {
        //response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setContentType("application/vnd.ms-excel");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-disposition", "attachment;filename=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        return response.getOutputStream();
    }

    /**
     * 开始组装 excel 文件系统使用
     */
    public static ExcelWriterHolder openExcelWriter(String fileName) {
        return openExcelWriter(fileName, null);
    }

    public static ExcelWriterHolder openExcelWriter(String fileName, Consumer<ExcelWriterBuilder> builderConsumer) {
        File file = new File(fileName);
        return new ExcelWriterHolder(file, builderConsumer);
    }

    /**
     * 开始组装 excel 输出流使用
     */
    public static ExcelWriterHolder openExcelWriter(@Nonnull OutputStream outputStream) {
        return openExcelWriter(outputStream, null);
    }

    public static ExcelWriterHolder openExcelWriter(@Nonnull OutputStream outputStream,
                                                    @Nullable Consumer<ExcelWriterBuilder> builderConsumer) {
        return new ExcelWriterHolder(outputStream, builderConsumer);
    }

    /**
     * excelWriter 操作类 顶层API保有者
     */
    public static class ExcelWriterHolder {

        private final ExcelWriter excelWriter;

        /**
         * 文件系统构造方法
         */
        public ExcelWriterHolder(@Nonnull File file, @Nullable Consumer<ExcelWriterBuilder> builderConsumer) {
            ExcelWriterBuilder builder = postProcessWriterBuilder(EasyExcel.write(file));
            if (builderConsumer != null) {
                builderConsumer.accept(builder);
            }
            this.excelWriter = builder.build();
        }

        /**
         * 输出流构造方法 可用于 WEB
         */
        public ExcelWriterHolder(@Nonnull OutputStream outputStream, @Nullable Consumer<ExcelWriterBuilder> builderConsumer) {
            ExcelWriterBuilder builder = postProcessWriterBuilder(EasyExcel.write(outputStream));
            if (builderConsumer != null) {
                builderConsumer.accept(builder);
            }
            this.excelWriter = builder.build();
        }

        /**
         * 简单说明页Excel VO对象
         */
        @Data
        @AllArgsConstructor
        private static class SimpleRowInfoVO {

            @ExcelIgnore
            private static final String DEFAULT_SHEET_NAME = "说明页";

            @ExcelIgnore
            private static final String DEFAULT_SHEET_HEAD = "简要说明";

            @ExcelIgnore
            private static final Boolean HEAD = Boolean.FALSE;

            @ExcelProperty
            private String rowInfo;

        }

        /**
         * 增加简单说明页, 注意 excel 单页存在最大行数限制
         */
        public ExcelWriterHolder appendInfoSheet(@Nonnull String... info) {
            AtomicInteger idx = new AtomicInteger(0);
            LinkedList<SimpleRowInfoVO> rowInfos = Arrays.stream(info)
                    .map(e -> idx.incrementAndGet() + "." + e)
                    .map(SimpleRowInfoVO::new)
                    .collect(Collectors.toCollection(LinkedList::new));
            rowInfos.addFirst(new SimpleRowInfoVO(SimpleRowInfoVO.DEFAULT_SHEET_HEAD));
            excelWriter.write(rowInfos, EasyExcel.writerSheet(SimpleRowInfoVO.DEFAULT_SHEET_NAME).needHead(false).build());
            return this;
        }

        /**
         * 单 sheet 页写数据, 注意 excel 单页存在最大行数限制
         */
        public <T> ExcelWriterHolder appendSingleHeaderOnlySheet(@Nonnull Class<T> head, @Nonnull String sheetName) {
            return this.appendSingleDataSheet(head, Collections.emptyList(), sheetName);
        }

        /**
         * 单 sheet 页写数据, 注意 excel 单页存在最大行数限制
         */
        public <T> ExcelWriterHolder appendSingleDataSheet(@Nonnull Class<T> head,
                                                           @Nonnull List<T> data,
                                                           @Nonnull String sheetName) {
            WriteSheet writeSheet = postProcessSheetBuilder(EasyExcel.writerSheet(sheetName)).head(head).build();
            excelWriter.write(data, writeSheet);
            return this;
        }

        /**
         * 分 sheet 页写数据, 注意 excel 单页存在最大行数限制
         * 默认分页 命名默认策略 表_1 表_2
         */
        public <T> ExcelWriterHolder appendPaginationDataSheet(@Nonnull Class<T> head,
                                                               @Nonnull List<T> data, int pageSize,
                                                               @Nonnull String sheetName) {
            return appendPaginationDataSheet(head, Lists.partition(data, pageSize), sheetName);
        }

        /**
         * 分 sheet 页写数据, 注意 excel 单页存在最大行数限制
         * 默认分页 自定义 sheet 命名策略
         */
        public <T> ExcelWriterHolder appendPaginationDataSheet(@Nonnull Class<T> head,
                                                               @Nonnull List<T> data, int pageSize,
                                                               @Nonnull String sheetName,
                                                               @Nonnull BiFunction<String, AtomicInteger, String> nameIterFunc) {
            return appendPaginationDataSheet(head, Lists.partition(data, pageSize), sheetName, nameIterFunc);
        }

        /**
         * 分 sheet 页写数据, 注意 excel 单页存在最大行数限制
         * 自定义分页 命名默认策略 表_1 表_2
         */
        public <T> ExcelWriterHolder appendPaginationDataSheet(@Nonnull Class<T> head,
                                                               @Nonnull List<List<T>> partitionDate,
                                                               @Nonnull String sheetName) {
            return appendPaginationDataSheet(head, partitionDate, sheetName,
                    (sName, serialNoIter) -> sName + "_" + serialNoIter.incrementAndGet());
        }

        /**
         * 分 sheet 页写数据, 注意 excel 单页存在最大行数限制
         * 自定义分页 自定义 sheet 命名策略
         */
        public <T> ExcelWriterHolder appendPaginationDataSheet(@Nonnull Class<T> head,
                                                               @Nonnull List<List<T>> partitionDate,
                                                               @Nonnull String sheetName,
                                                               @Nonnull BiFunction<String, AtomicInteger, String> nameIterFunc) {
            AtomicInteger serialNo = new AtomicInteger(0);
            partitionDate.forEach(e -> {
                WriteSheet writeSheet = postProcessSheetBuilder(EasyExcel.writerSheet(nameIterFunc.apply(sheetName, serialNo))).head(head).build();
                excelWriter.write(e, writeSheet);
            });
            return this;
        }

        /**
         * 单 sheet 页写行合并数据 (同 GROUP BY), 注意 excel 单页存在最大行数限制
         */
        public <T> ExcelWriterHolder appendSingleGroupByDataSheet(@Nonnull Class<T> head,
                                                                  @Nonnull List<T> data,
                                                                  @Nonnull String sheetName,
                                                                  @Nonnull Integer... needMergeColumnIndex) {
            VerticalRowGroupByMergeStrategy.validateNeedMergeColumnIndex(needMergeColumnIndex);
            WriteSheet writeSheet = postProcessSheetBuilder(EasyExcel.writerSheet(sheetName)).head(head)
                    .registerWriteHandler(VerticalRowGroupByMergeStrategy.newInstance(needMergeColumnIndex, data.size()))
                    .build();
            excelWriter.write(data, writeSheet);
            return this;
        }

        /**
         * 多 sheet 页写行合并数据 (同 GROUP BY), 注意 excel 单页存在最大行数限制
         * 默认分页 自定义 sheet 命名策略
         */
        public <T> ExcelWriterHolder appendPaginationGroupByDataSheet(@Nonnull Class<T> head,
                                                                      @Nonnull List<T> data, int pageSize,
                                                                      @Nonnull String sheetName,
                                                                      @Nonnull Integer... needMergeColumnIndex) {
            return appendPaginationGroupByDataSheet(head, Lists.partition(data, pageSize), sheetName, needMergeColumnIndex);
        }

        /**
         * 多 sheet 页写行合并数据 (同 GROUP BY), 注意 excel 单页存在最大行数限制
         * 默认分页 自定义 sheet 命名策略
         */
        public <T> ExcelWriterHolder appendPaginationGroupByDataSheet(@Nonnull Class<T> head,
                                                                      @Nonnull List<T> data, int pageSize,
                                                                      @Nonnull String sheetName,
                                                                      @Nonnull BiFunction<String, AtomicInteger, String> nameIterFunc,
                                                                      @Nonnull Integer... needMergeColumnIndex) {
            return appendPaginationGroupByDataSheet(head, Lists.partition(data, pageSize), sheetName, nameIterFunc, needMergeColumnIndex);
        }

        /**
         * 多 sheet 页写行合并数据 (同 GROUP BY), 注意 excel 单页存在最大行数限制
         * 自定义分页 命名默认策略 表_1 表_2
         */
        public <T> ExcelWriterHolder appendPaginationGroupByDataSheet(@Nonnull Class<T> head,
                                                                      @Nonnull List<List<T>> partitionDate,
                                                                      @Nonnull String sheetName,
                                                                      @Nonnull Integer... needMergeColumnIndex) {
            return appendPaginationGroupByDataSheet(head, partitionDate, sheetName,
                    (sName, serialNoIter) -> sName + "_" + serialNoIter.incrementAndGet(), needMergeColumnIndex);
        }

        /**
         * 多 sheet 页写行合并数据 (同 GROUP BY), 注意 excel 单页存在最大行数限制
         * 自定义分页 自定义 sheet 命名策略
         */
        public <T> ExcelWriterHolder appendPaginationGroupByDataSheet(@Nonnull Class<T> head,
                                                                      @Nonnull List<List<T>> partitionDate,
                                                                      @Nonnull String sheetName,
                                                                      @Nonnull BiFunction<String, AtomicInteger, String> nameIterFunc,
                                                                      @Nonnull Integer... needMergeColumnIndex) {
            VerticalRowGroupByMergeStrategy.validateNeedMergeColumnIndex(needMergeColumnIndex);
            AtomicInteger serialNo = new AtomicInteger(0);
            partitionDate.forEach(e -> {
                WriteSheet writeSheet = postProcessSheetBuilder(EasyExcel.writerSheet(nameIterFunc.apply(sheetName, serialNo))).head(head)
                        .registerWriteHandler(VerticalRowGroupByMergeStrategy.newInstance(needMergeColumnIndex, e.size()))
                        .build();
                excelWriter.write(e, writeSheet);
            });
            return this;
        }

        /**
         * 返回链式自身
         */
        public ExcelWriterHolder identity(@Nonnull Consumer<ExcelWriterHolder> thisExcelWriterHolder) {
            thisExcelWriterHolder.accept(this);
            return this;
        }

        public ExcelWriterHolder customizedUnsafe(@Nonnull Consumer<ExcelWriter> giveAwayExcelWriterUnsafe) {
            giveAwayExcelWriterUnsafe.accept(excelWriter);
            return this;
        }

        public ExcelWriterHolder customizedUnsafe(@Nonnull BiConsumer<ExcelWriterHolder, ExcelWriter> giveAwayAllUnsafe) {
            giveAwayAllUnsafe.accept(this, excelWriter);
            return this;
        }

        /**
         * 执行写入
         */
        public void flush() {
            excelWriter.finish();
        }

        /**
         * 调用构造时候注册公共转换器等
         */
        private static ExcelWriterBuilder postProcessWriterBuilder(ExcelWriterBuilder excelWriterBuilder) {
            return excelWriterBuilder
                    .registerConverter(LOCAL_DATE_CONVERTER)
                    .registerConverter(LOCAL_TIME_CONVERTER)
                    .registerConverter(LOCAL_DATE_TIME_CONVERTER);
        }

        /**
         * 长度自适应策略
         */
        private ExcelWriterSheetBuilder postProcessSheetBuilder(ExcelWriterSheetBuilder excelWriterSheetBuilder) {
            return excelWriterSheetBuilder.registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .registerWriteHandler(EasyExcelUtils.DEFAULT_SHEET_STYLE);
        }

    }

    /**
     * 文件系统测试 Dome
     */
    public static void main(String[] args) {
        @Data
        @AllArgsConstructor
        class Stu {

            @ExcelProperty("学生姓名")
            private String name;

            @ExcelProperty("年龄")
            private Integer age;

            @ExcelProperty("生日")
            private LocalDateTime birthday;

            @ExcelProperty("入学日期")
            private LocalDate date;

            @ExcelProperty("入学时间")
            private LocalTime time;

        }
        List<Stu> stuList = Arrays.asList(
                new Stu("Tom", 10, LocalDateTime.now(), LocalDate.now(), LocalTime.now()),
                new Stu("Tom", 20, LocalDateTime.now(), LocalDate.now(), LocalTime.now()),
                new Stu("Tom", 30, LocalDateTime.now(), LocalDate.now(), LocalTime.now()),
                new Stu("游戏结束", 30, LocalDateTime.now(), LocalDate.now(), LocalTime.now()),
                new Stu("游戏结束", 30, LocalDateTime.now(), LocalDate.now(), LocalTime.now()));
        @Data
        @AllArgsConstructor
        class Teacher {

            @ExcelProperty("教师")
            private String name;

            @ExcelProperty("是否")
            private Boolean flag;

        }
        List<Teacher> teacherList = Arrays.asList(
                new Teacher("张三", false),
                new Teacher("张三", true));
        @Data
        @AllArgsConstructor
        class Tree {

            @ExcelProperty("第一层")
            private String level_1;

            @ExcelProperty("第二层")
            private String level_2;

            @ExcelProperty("第三层")
            private String level_3;

            @ExcelProperty("第四层")
            private String level_4;

            @ExcelProperty("层五层")
            private String level_5;

            @ExcelProperty("值")
            private String value;

        }
        List<Tree> treeList = Arrays.asList(
                new Tree(null, "111", "XXX", "你", "q", "0"),
                new Tree(null, "222", "XXX", "你", "q", "1"),
                new Tree("AAA", "222", "XXX", "你", "w", "2"),
                new Tree("AAA", "222", "XXX", "你", "w", "3"),
                new Tree("AAA", "222", "YYY", "你", "e", "4"),
                new Tree("AAA", "333", "YYY", "你", "e", "5"),
                new Tree("BBB", "333", "XXX", "我", "r", "6"),
                new Tree("BBB", "333", "ZZZ", "我", "r", "7"),
                new Tree("BBB", "333", "ZZZ", "我", "t", "8"),
                new Tree("BBB", "444", "ZZZ", "我", "t", "9"),
                new Tree("BBB", "555", "ZZZ", "他", "y", "10"),
                new Tree("CCC", "555", "ZZZ", "他", "u", "11"),
                new Tree("CCC", "666", "ZZZ", "他", "i", "12"),
                new Tree("CCC", "666", "DDD", "他", "o", "13"),
                new Tree("CCC", "666", "DDD", "他", "o", "14"),
                new Tree("CCC", "666", "DDD", "她", "p", "15"));
        EasyExcelUtils.openExcelWriter(System.getProperty("user.dir") + File.separator + UUID.randomUUID().toString().replaceAll("-", "") + ".xlsx")
                .appendInfoSheet("文件系统写 Excel 表格", "分页数据 + 单页数据")
                .appendPaginationDataSheet(Stu.class, stuList, 3, "学生表")
                .appendSingleDataSheet(Teacher.class, teacherList, "老师表")
                .appendSingleGroupByDataSheet(Tree.class, treeList, "额度树12345", 1, 2, 3, 4, 5)
                .appendSingleGroupByDataSheet(Tree.class, treeList, "额度树34", 3, 4)
                .appendSingleGroupByDataSheet(Tree.class, treeList, "额度树35", 3, 5)
                .appendSingleGroupByDataSheet(Tree.class, treeList, "额度树135", 1, 3, 5)
                .appendSingleGroupByDataSheet(Tree.class, treeList, "额度树125", 1, 2, 5)
                .appendSingleGroupByDataSheet(Tree.class, treeList, "额度树14", 1, 4, 40)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 8, "额8度1树", 1)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 8, "额8度2树", 1, 2)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 8, "额8度3树", 1, 2, 3)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 8, "额8度4树", 1, 2, 3, 4)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 8, "额8度5树", 1, 2, 3, 4, 5)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 7, "额7度1树", 1)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 7, "额7度2树", 1, 2)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 7, "额7度3树", 1, 2, 3)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 7, "额7度4树", 1, 2, 3, 4)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 7, "额7度5树", 1, 2, 3, 4, 5)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 6, "额6度1树", 1)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 6, "额6度2树", 1, 2)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 6, "额6度3树", 1, 2, 3)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 6, "额6度4树", 1, 2, 3, 4)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 6, "额6度5树", 1, 2, 3, 4, 5)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 5, "额5度1树", 1)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 5, "额5度2树", 1, 2)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 5, "额5度3树", 1, 2, 3)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 5, "额5度4树", 1, 2, 3, 4)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 5, "额5度5树", 1, 2, 3, 4, 5)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 4, "额4度1树", 1)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 4, "额4度2树", 1, 2)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 4, "额4度3树", 1, 2, 3)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 4, "额4度4树", 1, 2, 3, 4)
                .appendPaginationGroupByDataSheet(Tree.class, treeList, 4, "额4度5树", 1, 2, 3, 4, 5)
                .flush();
    }

    /**
     * 相同内容向上合并类似 GroupBy 策略
     *
     * @author 小李白 @kf0503
     */
    public static final class VerticalRowGroupByMergeStrategy extends AbstractMergeStrategy {

        private final LinkedHashMap<Integer, Integer> realColIdxToLogicColIdx;

        private final int fistColIdx;

        private final int dataSize;

        private int headRowBias;

        private List<String> preValRow;

        private List<Integer> regionStartCursor;

        private boolean lastRowLeftEffectMergeFlag;

        private int R_I;

        private int C1I;

        private String cv;

        private String pv;

        private Sheet sheet;

        private VerticalRowGroupByMergeStrategy(Integer[] mergeColNumArr, int dataSize) {
            this.fistColIdx = mergeColNumArr[0] - 1;
            this.dataSize = dataSize;
            this.realColIdxToLogicColIdx = new LinkedHashMap<>();
            for (int i = 0; i < mergeColNumArr.length; i++) {
                realColIdxToLogicColIdx.put(mergeColNumArr[i] - 1, i);
            }
        }

        public static VerticalRowGroupByMergeStrategy newInstance(Integer[] needMergeColumnIndex, int dataSize) {
            validateNeedMergeColumnIndex(needMergeColumnIndex);
            return new VerticalRowGroupByMergeStrategy(needMergeColumnIndex, dataSize);
        }

        public static void validateNeedMergeColumnIndex(Integer[] needMergeColumnIndex) {
            int length = needMergeColumnIndex.length;
            if (length == 0) {
                throw new RuntimeException("合并列参数为空");
            }
            Optional<Integer> ignored = Arrays.stream(needMergeColumnIndex).reduce((p, v) -> {
                if (p >= v) {
                    throw new RuntimeException("非递增");
                }
                return v;
            });
            if (needMergeColumnIndex[0] < 1) {
                throw new RuntimeException("合并列最前列为1, 请勿传0或小于0的数字");
            }
        }

        /**
         * 核心 GroupBy 合并算法
         *
         * @author 小李白 @kf0503
         * <p>
         * version 0.1 增加了第一列合并策略
         * version 0.2 改进了从第一列开始的连续多列和任一一列策略
         * version 0.3 改进了仅要求从左到右增大的若干列合并策略
         * version 1.0 采用了卫语句优化了代码且增加了注释说明
         */
        @Override
        protected void merge(Sheet sheet, Cell cell, Head head, Integer relativeRowIndex) {
            /* ************************************************************************
             * 假设如下列表 一行一行下值
             * ************************************************************************
             * 00 01 02 03 04 05 -- 先处理第一行第一列 特殊处理 主要是初始化全局变量 再处理剩下的列
             * 10 .. ..          -- 先处理每行与上一行不一样情况 不带自己向上合并一次 剩下一样的情况
             * 20 21 ..
             * 30 31 32 33 34 35 -- 再处理最后一行 第一列先带自己向上合并一次 能合并说明之后一行也能
             *                      向上合并 如果合并不了就提示后一列也不能合并 但得调用方法一次更新
             *                      行指针列表到到最后 有始有终 提示 这里不存在不一样情况 上面处理了
             * 20 21 ..          -- 如果是第一列与同列上一行相等 直接不处理 剩下非第一列会受到上一列
             *                      的影响 表现在同行继承上一列的上分界线 而且是一条线划到最后一列的
             * *************************************************************************/
            moveRowColCursor(relativeRowIndex, cell);
            if (isNotTargetCol()) {
                return;
            }
            fetchCellValue(cell);
            if (isFirstRow()) {
                if (isFirstCol()) {
                    globalInit(cell, sheet);
                }
                firstRowColInit();
                return;
            }
            fetchPreValue();
            if (!sameValue()) {
                addMergedRegion(false);
                if (isLastRow()) {
                    resetLastRowLeftEffectMergeFlag();
                }
                return;
            }
            if (isLastRow()) {
                if (!addMergedRegion(getLastRowLeftEffectMergeFlag())) {
                    resetLastRowLeftEffectMergeFlag();
                }
                return;
            }
            if (!isFirstCol() && preColEffectMerge()) {
                addMergedRegion(false);
            }
        }

        private boolean sameValue() {
            return Objects.equals(pv, cv);
        }

        private void moveRowColCursor(Integer relativeRowIndex, Cell cell) {
            this.R_I = relativeRowIndex;
            this.C1I = cell.getColumnIndex();
        }

        private void fetchPreValue() {
            this.pv = preValRow.get(realColIdxToLogicColIdx.get(C1I));
        }

        private boolean isNotTargetCol() {
            return !realColIdxToLogicColIdx.containsKey(C1I);
        }

        private void globalInit(Cell cell, Sheet sheet) {
            this.sheet = sheet;
            this.headRowBias = cell.getRowIndex();
            this.preValRow = new ArrayList<>();
            this.regionStartCursor = new ArrayList<>();
            setLastRowLeftEffectMergeFlag();
        }

        private void setLastRowLeftEffectMergeFlag() {
            this.lastRowLeftEffectMergeFlag = true;
        }

        private void resetLastRowLeftEffectMergeFlag() {
            this.lastRowLeftEffectMergeFlag = false;
        }

        private boolean getLastRowLeftEffectMergeFlag() {
            return this.lastRowLeftEffectMergeFlag;
        }

        private void firstRowColInit() {
            preValRow.add(cv);
            regionStartCursor.add(0);
        }

        private boolean isFirstRow() {
            return R_I == 0;
        }

        private boolean isFirstCol() {
            return C1I == fistColIdx;
        }

        private boolean isLastRow() {
            return R_I == dataSize - 1;
        }

        /**
         * 前一列单元格是否提示继续合并
         */
        private boolean preColEffectMerge() {
            return regionStartCursor.get(realColIdxToLogicColIdx.get(C1I) - 1) == R_I;
        }

        /**
         * 增加合并单元
         */
        private boolean addMergedRegion(boolean lastRowInvolved) {
            boolean add = false;
            int A_I = regionStartCursor.get(realColIdxToLogicColIdx.get(C1I)) + headRowBias;
            int V_I = R_I + headRowBias - (lastRowInvolved ? 0 : 1);
            if (V_I > A_I) {
                sheet.addMergedRegionUnsafe(new CellRangeAddress(A_I, V_I, C1I, C1I));
                add = true;
            }
            Integer L1I = realColIdxToLogicColIdx.get(C1I);
            regionStartCursor.set(L1I, R_I);
            preValRow.set(L1I, cv);
            return add;
        }

        /**
         * 获取当前单元格的文本值
         */
        private void fetchCellValue(Cell cell) {
            switch (cell.getCellType()) {
                case STRING:
                    cv = cell.getStringCellValue();
                    break;
                case NUMERIC:
                    cv = String.valueOf(cell.getNumericCellValue());
                    break;
                case BOOLEAN:
                    cv = String.valueOf(cell.getBooleanCellValue());
                    break;
                case BLANK:
                    cv = CommonConstant.EMPTY;
                    break;
                default:
                    throw new RuntimeException();
            }
        }

    }

}
