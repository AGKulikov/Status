// Standalone declarations for this arm64 target only. No system implementation
// or SDK is bundled. The Xcode build of App.m uses its real SDK instead.
typedef _Bool BOOL;
typedef double CGFloat;
typedef long NSInteger;
typedef unsigned long NSUInteger;
#define YES __objc_yes
#define NO __objc_no
#define nil ((id)0)
#define NULL ((void *)0)
#define UIFontWeightBold 0.4
#define UIFontWeightSemibold 0.3
#define UIFontWeightRegular 0.0
enum { UIControlStateNormal=0, UIButtonTypeSystem=1, UILayoutConstraintAxisVertical=1,
       UIControlEventTouchUpInside=64, NSDataReadingMappedIfSafe=1 };
typedef struct { CGFloat top, left, bottom, right; } UIEdgeInsets;
static inline UIEdgeInsets UIEdgeInsetsMake(CGFloat t, CGFloat l, CGFloat b, CGFloat r) {
    return (UIEdgeInsets){t,l,b,r};
}
@class NSString, NSURL, NSArray, NSDictionary, NSDate, UIWindowScene, UISceneSession,
       UISceneConnectionOptions, NSBundle, UILabel, UIButton, NSSet;
extern unsigned char *CC_SHA256(const void *, unsigned int, unsigned char *);
extern int UIApplicationMain(int,char **,NSString *,NSString *);
extern NSString *NSStringFromClass(Class);
extern NSString *const UIPasteboardOptionLocalOnly;
extern NSString *const UIPasteboardOptionExpirationDate;
__attribute__((objc_root_class))
@interface NSObject { Class isa; }
+ (instancetype)alloc;
- (instancetype)init;
+ (Class)class;
- (BOOL)isKindOfClass:(Class)c;
@end
@interface NSString : NSObject
+ (instancetype)stringWithUTF8String:(const char *)str;
+ (instancetype)stringWithFormat:(NSString *)format, ...;
@end
@interface NSArray : NSObject
+ (instancetype)arrayWithObjects:(const id [])objs count:(NSUInteger)count;
@end
@interface NSDictionary : NSObject
+ (instancetype)dictionaryWithObjects:(const id [])objects forKeys:(const id [])keys count:(NSUInteger)n;
@end
@interface NSNumber : NSObject
+ (instancetype)numberWithBool:(BOOL)b;
@end
@interface NSDate : NSObject
+ (instancetype)dateWithTimeIntervalSinceNow:(double)seconds;
@end
@interface NSURL : NSObject
@property(readonly,getter=isFileURL) BOOL fileURL;
@end
@interface NSBundle : NSObject
+ (instancetype)mainBundle;
- (NSURL *)URLForResource:(NSString *)name withExtension:(NSString *)extension;
- (id)objectForInfoDictionaryKey:(NSString *)key;
@end
@interface NSData : NSObject
@property(readonly) const void *bytes;
@property(readonly) NSUInteger length;
+ (instancetype)dataWithContentsOfURL:(NSURL *)file options:(NSUInteger)options error:(id *)error;
@end
@protocol UIWindowSceneDelegate @end
@protocol UIApplicationDelegate @end
@interface UIResponder : NSObject @end
@interface UIScene : UIResponder @end
@interface UIWindowScene : UIScene @end
@interface UIColor : NSObject
+ (instancetype)colorWithRed:(CGFloat)r green:(CGFloat)g blue:(CGFloat)b alpha:(CGFloat)a;
@end
@interface UIFont : NSObject
+ (instancetype)systemFontOfSize:(CGFloat)s weight:(CGFloat)w;
+ (instancetype)monospacedSystemFontOfSize:(CGFloat)s weight:(CGFloat)w;
@end
@interface UIFontMetrics : NSObject
+ (instancetype)defaultMetrics;
- (UIFont *)scaledFontForFont:(UIFont *)f;
@end
@interface CALayer : NSObject
@property CGFloat cornerRadius;
@end
@interface NSLayoutConstraint : NSObject
@property(getter=isActive) BOOL active;
+ (void)activateConstraints:(NSArray *)c;
@end
@interface NSLayoutAnchor : NSObject
- (NSLayoutConstraint *)constraintEqualToAnchor:(NSLayoutAnchor *)a constant:(CGFloat)n;
- (NSLayoutConstraint *)constraintGreaterThanOrEqualToConstant:(CGFloat)n;
@end
#define ANCHORS \
@property(readonly) NSLayoutAnchor *leadingAnchor, *trailingAnchor, *topAnchor, *bottomAnchor, *widthAnchor, *heightAnchor;
@interface UILayoutGuide : NSObject
ANCHORS
@end
@interface UIView : UIResponder
ANCHORS
@property(strong) UIColor *backgroundColor;
@property(readonly) CALayer *layer;
@property BOOL translatesAutoresizingMaskIntoConstraints;
@property UIEdgeInsets layoutMargins;
@property(readonly) UILayoutGuide *safeAreaLayoutGuide;
@property(copy) NSString *accessibilityLabel;
- (void)addSubview:(UIView *)v;
@end
@interface UIViewController : UIResponder
@property(strong) UIView *view;
- (void)viewDidLoad;
@end
@interface UIWindow : UIView
@property(strong) UIViewController *rootViewController;
- (instancetype)initWithWindowScene:(UIWindowScene *)s;
- (void)makeKeyAndVisible;
@end
@interface UIStackView : UIView
@property NSInteger axis;
@property CGFloat spacing;
@property(getter=isLayoutMarginsRelativeArrangement) BOOL layoutMarginsRelativeArrangement;
- (instancetype)initWithArrangedSubviews:(NSArray *)rows;
- (void)addArrangedSubview:(UIView *)v;
@end
@interface UIScrollView : UIView
@property(readonly) UILayoutGuide *contentLayoutGuide, *frameLayoutGuide;
@end
@interface UILabel : UIView
@property(copy) NSString *text;
@property(strong) UIFont *font;
@property(strong) UIColor *textColor;
@property NSInteger numberOfLines;
@property BOOL adjustsFontForContentSizeCategory, adjustsFontSizeToFitWidth;
@property CGFloat minimumScaleFactor;
@end
@interface UIButton : UIView
+ (instancetype)buttonWithType:(NSInteger)type;
- (void)setTitle:(NSString *)title forState:(NSUInteger)state;
- (void)setTitleColor:(UIColor *)color forState:(NSUInteger)state;
@property(readonly) UILabel *titleLabel;
- (void)addTarget:(id)obj action:(SEL)selector forControlEvents:(NSUInteger)events;
@end
@interface UIPasteboard : NSObject
+ (instancetype)generalPasteboard;
- (void)setItems:(NSArray *)items options:(NSDictionary *)options;
@end
