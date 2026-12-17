package com.qanvor.kaka.modules.product.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.config.FileStorageProperties;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.product.dto.ProductSaveRequest;
import com.qanvor.kaka.modules.product.entity.Category;
import com.qanvor.kaka.modules.product.entity.Product;
import com.qanvor.kaka.modules.product.mapper.CategoryMapper;
import com.qanvor.kaka.modules.product.mapper.ProductMapper;
import com.qanvor.kaka.security.MerchantScope;
import com.qanvor.kaka.security.UserContext;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    /** R-18：公开商品视图，剔除 packageUrl / externalLink 等私有或跳转字段。 */
    @Data
    public static class PublicProductView {
        private Long id;
        private Long categoryId;
        private String groupName;
        private String name;
        private String description;
        private BigDecimal price;
        private BigDecimal faceValue;
        private Integer stock;
        private String deliverType;
        private String imageUrl;
        private Integer salesCount;
        private LocalDateTime createTime;
    }

    private static final DateTimeFormatter PACKAGE_DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final Set<String> PACKAGE_CATEGORIES = Set.of("数字产品", "应用软件");

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final UserMapper userMapper;
    private final MerchantScope merchantScope;
    private final FileStorageProperties fileStorageProperties;

    public PageResult<PublicProductView> pagePublic(long pageNum, long pageSize, Long categoryId, String keyword) {
        QueryWrapper qw = QueryWrapper.create()
                .where(Product::getDeleted).eq(false)
                .and(Product::getStatus).eq("ON_SHELF")
                .and(Product::getAuditStatus).eq("APPROVED");
        if (categoryId != null) {
            qw.and(Product::getCategoryId).eq(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(Product::getName).like(keyword);
        }
        qw.orderBy(Product::getSalesCount).desc();
        Page<Product> page = productMapper.paginate(Page.of(pageNum, pageSize), qw);
        List<PublicProductView> views = page.getRecords().stream()
                .map(this::toPublicView).collect(Collectors.toList());
        return new PageResult<>(views, page.getTotalRow(), pageNum, pageSize);
    }

    /** R-18：公开详情强制 ON_SHELF + APPROVED，且返回 DTO 不含私有字段。 */
    public PublicProductView getPublic(Long id) {
        Product product = productMapper.selectOneByQuery(QueryWrapper.create()
                .where(Product::getId).eq(id)
                .and(Product::getDeleted).eq(false)
                .and(Product::getStatus).eq("ON_SHELF")
                .and(Product::getAuditStatus).eq("APPROVED"));
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在或未上架");
        }
        return toPublicView(product);
    }

    private PublicProductView toPublicView(Product product) {
        PublicProductView view = new PublicProductView();
        view.setId(product.getId());
        view.setCategoryId(product.getCategoryId());
        view.setGroupName(product.getGroupName());
        view.setName(product.getName());
        view.setDescription(product.getDescription());
        view.setPrice(product.getPrice());
        view.setFaceValue(product.getFaceValue());
        view.setStock(product.getStock());
        view.setDeliverType(product.getDeliverType());
        view.setImageUrl(product.getImageUrl());
        view.setSalesCount(product.getSalesCount());
        view.setCreateTime(product.getCreateTime());
        return view;
    }

    public PageResult<Product> pageAdmin(long pageNum, long pageSize, Long merchantId, Long categoryId, String keyword, String auditStatus) {
        QueryWrapper qw = QueryWrapper.create().where(Product::getDeleted).eq(false);
        if (merchantScope.isMerchant()) {
            qw.and(Product::getMerchantId).eq(merchantScope.currentMerchantId());
        } else if (merchantId != null) {
            qw.and(Product::getMerchantId).eq(merchantId);
        }
        if (categoryId != null) {
            qw.and(Product::getCategoryId).eq(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(Product::getName).like(keyword);
        }
        if (auditStatus != null && !auditStatus.isBlank()) {
            qw.and(Product::getAuditStatus).eq(auditStatus);
        }
        qw.orderBy(Product::getCreateTime).desc();
        Page<Product> page = productMapper.paginate(Page.of(pageNum, pageSize), qw);
        return new PageResult<>(page.getRecords(), page.getTotalRow(), pageNum, pageSize);
    }

    public Product get(Long id) {
        Product product = productMapper.selectOneById(id);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    public Product create(ProductSaveRequest req) {
        User current = currentUser();
        Product product = new Product();
        copyToProduct(req, product);
        product.setMerchantId(current.getMerchantId() != null ? current.getMerchantId() : current.getId());
        product.setStock(0);
        product.setSalesCount(0);
        product.setStatus("OFF_SHELF");
        product.setAuditStatus("PENDING");
        product.setCreateTime(LocalDateTime.now());
        product.setUpdateTime(LocalDateTime.now());
        product.setDeleted(false);
        productMapper.insert(product);
        return product;
    }

    public Product update(ProductSaveRequest req) {
        Product product = get(req.getId());
        ensureOwnership(product);
        copyToProduct(req, product);
        product.setUpdateTime(LocalDateTime.now());
        productMapper.update(product);
        return product;
    }

    public void changeStatus(Long id, String status) {
        Product product = get(id);
        ensureOwnership(product);
        if (!"ON_SHELF".equals(status) && !"OFF_SHELF".equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上下架状态非法");
        }
        product.setStatus(status);
        product.setUpdateTime(LocalDateTime.now());
        productMapper.update(product);
    }

    public void audit(Long id, boolean approve, String reason) {
        Product product = get(id);
        product.setAuditStatus(approve ? "APPROVED" : "REJECTED");
        product.setUpdateTime(LocalDateTime.now());
        productMapper.update(product);
    }

    public void delete(Long id) {
        Product product = get(id);
        ensureOwnership(product);
        product.setDeleted(true);
        product.setUpdateTime(LocalDateTime.now());
        productMapper.update(product);
    }

    /** 仅数字产品 / 应用软件分类支持上传和交付私有压缩包。 */
    public boolean isPackageCategory(Long categoryId) {
        if (categoryId == null) {
            return false;
        }
        Category category = categoryMapper.selectOneById(categoryId);
        return category != null
                && !Boolean.TRUE.equals(category.getDeleted())
                && "ENABLE".equals(category.getStatus())
                && category.getName() != null
                && PACKAGE_CATEGORIES.contains(category.getName().trim());
    }

    /** 上传压缩包到独立私有目录，返回仅供内部识别的相对访问地址。 */
    public String uploadPackage(Long categoryId, MultipartFile file) {
        if (!isPackageCategory(categoryId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅数字产品/应用软件分类支持上传压缩包");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的压缩包");
        }
        String extension = extension(file.getOriginalFilename());
        Set<String> allowed = allowedPackageExtensions();
        if (extension == null || !allowed.contains(extension)) {
            throw new BusinessException("不支持的压缩包格式，仅支持: " + String.join(", ", allowed));
        }
        long maxBytes = fileStorageProperties.getPackageMaxSizeMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BusinessException("压缩包大小不能超过 " + fileStorageProperties.getPackageMaxSizeMb() + "MB");
        }
        String datePath = LocalDate.now().format(PACKAGE_DATE_DIR);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path targetDir = packageRoot().resolve(datePath);
        try {
            Files.createDirectories(targetDir);
            file.transferTo(targetDir.resolve(fileName));
        } catch (IOException e) {
            throw new BusinessException("压缩包上传失败：" + e.getMessage());
        }
        return fileStorageProperties.normalizedPackageUrlPrefix() + "/" + datePath + "/" + fileName;
    }

    private void copyToProduct(ProductSaveRequest req, Product product) {
        product.setCategoryId(req.getCategoryId());
        product.setGroupName(req.getGroupName());
        product.setName(req.getName());
        product.setDescription(req.getDescription());
        product.setPrice(req.getPrice());
        product.setFaceValue(req.getFaceValue());
        product.setDeliverType(req.getDeliverType() == null ? "AUTO" : req.getDeliverType());
        product.setImageUrl(req.getImageUrl());
        product.setExternalLink(req.getExternalLink());
        product.setPackageUrl(validatedPackageUrl(req.getCategoryId(), req.getPackageUrl()));
    }

    private String validatedPackageUrl(Long categoryId, String packageUrl) {
        if (packageUrl == null || packageUrl.isBlank()) {
            return null;
        }
        if (!isPackageCategory(categoryId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅数字产品/应用软件分类支持配置压缩包");
        }
        String value = packageUrl.trim();
        Path path = resolvePackagePath(value);
        if (path == null || !Files.isRegularFile(path)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "压缩包不存在，请重新上传");
        }
        return value;
    }

    private Path resolvePackagePath(String packageUrl) {
        if (packageUrl == null || packageUrl.isBlank()) {
            return null;
        }
        String prefix = fileStorageProperties.normalizedPackageUrlPrefix() + "/";
        String value = packageUrl.trim();
        if (!value.startsWith(prefix)) {
            return null;
        }
        String relative = value.substring(prefix.length());
        if (relative.isBlank() || relative.contains("..")) {
            return null;
        }
        Path root = packageRoot();
        Path target = root.resolve(relative).normalize();
        return target.startsWith(root) ? target : null;
    }

    private Path packageRoot() {
        String configured = fileStorageProperties.getPackageStoragePath();
        if (configured == null || configured.isBlank()) {
            configured = "./private-packages";
        }
        return Paths.get(configured).toAbsolutePath().normalize();
    }

    private Set<String> allowedPackageExtensions() {
        String configured = fileStorageProperties.getPackageAllowedExtensions();
        if (configured == null || configured.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(configured.split(","))
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet());
    }

    private String extension(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return null;
        }
        String name = originalName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            return null;
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private User currentUser() {
        Long userId = UserContext.currentUserId();
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态无效");
        }
        return user;
    }

    private void ensureOwnership(Product product) {
        merchantScope.ensureProductOwned(product.getId());
    }
}
